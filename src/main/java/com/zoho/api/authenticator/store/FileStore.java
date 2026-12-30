package com.zoho.api.authenticator.store;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

import com.opencsv.CSVReader;
import com.opencsv.CSVWriter;
import com.zoho.api.authenticator.OAuthToken;
import com.zoho.api.authenticator.Token;
import com.zoho.crm.api.UserSignature;
import com.zoho.crm.api.exception.SDKException;
import com.zoho.crm.api.util.Constants;

public class FileStore implements TokenStore
{
	/**
	 * One in-process lock per token file, shared by every FileStore instance pointing at the same file.
	 * FileChannel locks are held per JVM, so threads in the same JVM must be serialised here first.
	 */
	private static final ConcurrentHashMap<String, ReentrantLock> FILE_LOCKS = new ConcurrentHashMap<>();

	private static final Charset CHARSET = Charset.defaultCharset();

	private String filePath;
	private final Path path;
	private final ReentrantLock fileLock;
	private String[] headers = new String[] { Constants.ID, Constants.USER_NAME, Constants.CLIENT_ID, Constants.CLIENT_SECRET, Constants.REFRESH_TOKEN, Constants.ACCESS_TOKEN, Constants.GRANT_TOKEN, Constants.EXPIRY_TIME, Constants.REDIRECT_URL, Constants.API_DOMAIN };

	@FunctionalInterface
	private interface LockedFileAction<T>
	{
		T run(FileChannel channel) throws Exception;
	}

	/**
	 * Creates an FileStore class instance with the specified parameters.
	 * 
	 * @param filePath A String containing the absolute file path to store tokens.
	 * @throws Exception if a problem occurs.
	 */
	public FileStore(String filePath) throws Exception
	{
		this.filePath = filePath;
		File file = new File(this.filePath);
		file.createNewFile(); // Atomic; no-op when the file already exists. Needed so the canonical path resolves symlinks.
		this.path = file.toPath();
		this.fileLock = FILE_LOCKS.computeIfAbsent(file.getCanonicalPath(), key -> new ReentrantLock());

		withLockedFile(channel -> {
			if (channel.size() == 0)
			{
				writeAll(channel, Collections.singletonList(this.headers));
				return null;
			}
			List<String[]> allContents = readAll(channel);
			if (!allContents.isEmpty() && allContents.get(0).length == 9)
			{
				allContents = allContents.stream().map(arr -> Arrays.copyOf(arr, arr.length + 1)).collect(Collectors.toList());
				allContents.set(0, this.headers);
				writeAll(channel, allContents);
			}
			return null;
		});
	}

	@Override
	public Token findToken(Token token) throws SDKException
	{
		if (!(token instanceof OAuthToken))
		{
			return token;
		}
		try
		{
			OAuthToken oauthToken = (OAuthToken) token;
			return withLockedFile(channel -> {
				List<String[]> allContents = readRows(channel);
				for (int index = 1; index < allContents.size(); index++)
				{
					String[] nextRecord = allContents.get(index);
					if (nextRecord.length > 1 && checkCondition(oauthToken, nextRecord))
					{
						setMergeData(oauthToken, nextRecord);
						return oauthToken;
					}
				}
				return null;
			});
		}
		catch (Exception ex)
		{
			throw new SDKException(Constants.TOKEN_STORE, Constants.GET_TOKEN_FILE_ERROR1, ex);
		}
	}

	@Override
	public void saveToken(Token token) throws SDKException
	{
		if (!(token instanceof OAuthToken))
		{
			return;
		}
		OAuthToken oauthToken = (OAuthToken) token;
		try
		{
			// The read, id generation and write happen under one file lock, so concurrent saves cannot pick the same id or overwrite each other's rows.
			withLockedFile(channel -> {
				Boolean isRowPresent = Boolean.FALSE;
				boolean generatedId = false;
				List<String[]> allContents = readRows(channel);
				for (int index = 1; index < allContents.size(); index++)
				{
					String[] nextRecord = allContents.get(index);
					if (nextRecord.length > 1)
					{
						if (oauthToken.getId() != null)
						{
							String id = getData(nextRecord[0]);
							if (id != null && id.equals(oauthToken.getId()))
							{
								isRowPresent = Boolean.TRUE;
							}
						}
						else
						{
							isRowPresent = checkCondition(oauthToken, nextRecord);
						}

						if (isRowPresent)
						{
							setMergeData(oauthToken, nextRecord);
							allContents.set(index, setToken(oauthToken));
							break;
						}
					}
				}

				if (!isRowPresent)
				{
					if (oauthToken.getId() != null || oauthToken.getUserSignature() != null)
					{
						if (oauthToken.getRefreshToken() == null && oauthToken.getGrantToken() == null && oauthToken.getAccessToken() == null)
						{
							throw new SDKException(Constants.TOKEN_STORE, Constants.GET_TOKEN_FILE_ERROR1);
						}
					}

					if (oauthToken.getId() == null)
					{
						generatedId = true;
						oauthToken.setId(generateId(allContents));
					}
					allContents.add(setToken(oauthToken));
				}

				try
				{
					writeAll(channel, allContents);
				}
				catch (Exception ex)
				{
					// A failed save must not leave a generated id on the token that could later match another user's row.
					if (generatedId)
					{
						oauthToken.setId(null);
					}
					throw ex;
				}
				return null;
			});
		}
		catch (SDKException ex)
		{
			throw ex;
		}
		catch (Exception ex)
		{
			throw new SDKException(Constants.TOKEN_STORE, Constants.SAVE_TOKEN_FILE_ERROR, ex);
		}
	}

	@Override
	public void deleteToken(String id) throws SDKException
	{
		try
		{
			withLockedFile(channel -> {
				Boolean isRowPresent = Boolean.FALSE;
				List<String[]> allContents = readRows(channel);
				for (int index = 1; index < allContents.size(); index++)
				{
					String[] nextRecord = allContents.get(index);
					if (nextRecord.length > 1)
					{
						String recordId = getData(nextRecord[0]);
						if (recordId != null && recordId.equals(id))
						{
							isRowPresent = Boolean.TRUE;
							allContents.remove(index);
							break;
						}
					}
				}
				writeAll(channel, allContents);
				if (!isRowPresent)
				{
					throw new SDKException(Constants.TOKEN_STORE, Constants.TOKEN_BY_ID_FILE_ERROR);
				}
				return null;
			});
		}
		catch (SDKException ex)
		{
			throw ex;
		}
		catch (Exception ex)
		{
			throw new SDKException(Constants.TOKEN_STORE, Constants.DELETE_TOKEN_FILE_ERROR, ex);
		}
	}

	@Override
	public List<Token> getTokens() throws SDKException
	{
		try
		{
			return withLockedFile(channel -> {
				List<Token> tokens = new ArrayList<Token>();
				List<String[]> allContents = readAll(channel);
				for (int index = 1; index < allContents.size(); index++)
				{
					String[] nextRecord = allContents.get(index);
					if (nextRecord.length > 1)
					{
						OAuthToken oauthToken = new OAuthToken();
						setMergeData(oauthToken, nextRecord);
						tokens.add(oauthToken);
					}
				}
				return tokens;
			});
		}
		catch (Exception ex)
		{
			throw new SDKException(Constants.TOKEN_STORE, Constants.GET_TOKENS_FILE_ERROR, ex);
		}
	}

	@Override
	public void deleteTokens() throws SDKException
	{
		try
		{
			withLockedFile(channel -> {
				writeAll(channel, Collections.singletonList(this.headers));
				return null;
			});
		}
		catch (Exception ex)
		{
			throw new SDKException(Constants.TOKEN_STORE, Constants.DELETE_TOKENS_FILE_ERROR, ex);
		}
	}

	@Override
	public Token findTokenById(String id) throws SDKException
	{
		try
		{
			return withLockedFile(channel -> {
				List<String[]> allContents = readRows(channel);
				for (int index = 1; index < allContents.size(); index++)
				{
					String[] nextRecord = allContents.get(index);
					if (nextRecord[0].equals(id))
					{
						OAuthToken oauthToken = new OAuthToken();
						setMergeData(oauthToken, nextRecord);
						return oauthToken;
					}
				}
				throw new SDKException(Constants.TOKEN_STORE, Constants.TOKEN_BY_ID_FILE_ERROR);
			});
		}
		catch (SDKException ex)
		{
			throw ex;
		}
		catch (Exception ex)
		{
			throw new SDKException(Constants.TOKEN_STORE, Constants.TOKEN_BY_ID_FILE_ERROR, ex);
		}
	}

	/**
	 * Runs the action while holding both the in-process lock and an OS-level lock on the token file, so that reads never see a half-written file and read-modify-write cycles from other threads or processes cannot interleave. All file I/O goes through the locked channel, which also keeps this working on platforms with mandatory file locks.
	 */
	private <T> T withLockedFile(LockedFileAction<T> action) throws Exception
	{
		this.fileLock.lock();
		try (FileChannel channel = FileChannel.open(this.path, StandardOpenOption.READ, StandardOpenOption.WRITE, StandardOpenOption.CREATE); FileLock lock = channel.lock())
		{
			return action.run(channel);
		}
		finally
		{
			this.fileLock.unlock();
		}
	}

	private List<String[]> readAll(FileChannel channel) throws Exception
	{
		ByteArrayOutputStream content = new ByteArrayOutputStream();
		ByteBuffer buffer = ByteBuffer.allocate(8192);
		channel.position(0);
		while (channel.read(buffer) != -1)
		{
			buffer.flip();
			content.write(buffer.array(), 0, buffer.limit());
			buffer.clear();
		}
		try (CSVReader csvReader = new CSVReader(new StringReader(new String(content.toByteArray(), CHARSET))))
		{
			return csvReader.readAll();
		}
	}

	private List<String[]> readRows(FileChannel channel) throws Exception
	{
		return readAll(channel).stream().filter(row -> row.length > 1).collect(Collectors.toList());
	}

	private void writeAll(FileChannel channel, List<String[]> allContents) throws IOException
	{
		StringWriter content = new StringWriter();
		try (CSVWriter csvWriter = new CSVWriter(content))
		{
			csvWriter.writeAll(allContents, false);
		}
		ByteBuffer buffer = ByteBuffer.wrap(content.toString().getBytes(CHARSET));
		channel.truncate(0);
		channel.position(0);
		while (buffer.hasRemaining())
		{
			channel.write(buffer);
		}
		channel.force(false);
	}

	private Boolean checkCondition(OAuthToken oauthToken, String[] nextRecord)
	{
		Boolean isRowPresent = Boolean.FALSE;
		if (oauthToken.getUserSignature() != null)
		{
			String name = oauthToken.getUserSignature().getName();
			String userName = getData(nextRecord[1]);
			if (name != null && name.length() > 0 && userName != null && userName.length() > 0 && name.equals(userName))
			{
				isRowPresent = Boolean.TRUE;
			}
		}
		else if (oauthToken.getAccessToken() != null && areAllObjectsNull(oauthToken.getClientId(), oauthToken.getClientSecret()))
		{
			String accessToken = getData(nextRecord[5]);
			if (accessToken != null && accessToken.length() > 0 && oauthToken.getAccessToken().length() > 0 && oauthToken.getAccessToken().equals(accessToken))
			{
				isRowPresent = Boolean.TRUE;
			}
		}
		else if ((oauthToken.getRefreshToken() != null || oauthToken.getGrantToken() != null) && oauthToken.getClientId() != null && oauthToken.getClientSecret() != null)
		{
			String grantToken = getData(nextRecord[6]);
			String refreshToken = getData(nextRecord[4]);
			if (grantToken != null && grantToken.length() > 0 && oauthToken.getGrantToken() != null && oauthToken.getGrantToken().length() > 0 && oauthToken.getGrantToken().equals(grantToken))
			{
				isRowPresent = Boolean.TRUE;
			}
			else if (refreshToken != null && refreshToken.length() > 0 && oauthToken.getRefreshToken() != null && oauthToken.getRefreshToken().length() > 0 && oauthToken.getRefreshToken().equals(refreshToken))
			{
				isRowPresent = Boolean.TRUE;
			}
		}
		return isRowPresent;
	}

	private String getData(String value)
	{
		return (value != null && !value.isEmpty() && value.length() > 0) ? value : null;
	}

	private void setMergeData(OAuthToken oauthToken, String[] nextRecord) throws SDKException
	{
		if (oauthToken.getId() == null)
		{
			oauthToken.setId(getData(nextRecord[0]));
		}
		if (oauthToken.getUserSignature() == null)
		{
			String name = getData(nextRecord[1]);
			if (name != null)
			{
				oauthToken.setUserSignature(new UserSignature(name));
			}
		}
		if (oauthToken.getClientId() == null)
		{
			oauthToken.setClientId(getData(nextRecord[2]));
		}
		if (oauthToken.getClientSecret() == null)
		{
			oauthToken.setClientSecret(getData(nextRecord[3]));
		}
		if (oauthToken.getRefreshToken() == null)
		{
			oauthToken.setRefreshToken(getData(nextRecord[4]));
		}
		if (oauthToken.getAccessToken() == null)
		{
			oauthToken.setAccessToken(getData(nextRecord[5]));
		}
		if (oauthToken.getGrantToken() == null)
		{
			oauthToken.setGrantToken(getData(nextRecord[6]));
		}
		if (oauthToken.getExpiresIn() == null)
		{
			String expiresIn = getData(nextRecord[7]);
			if (expiresIn != null)
			{
				oauthToken.setExpiresIn(String.valueOf(expiresIn));
			}
		}
		if (oauthToken.getRedirectURL() == null)
		{
			oauthToken.setRedirectURL(getData(nextRecord[8]));
		}
		if (oauthToken.getAPIDomain() == null)
		{
			oauthToken.setAPIDomain(getData(nextRecord[9]));
		}
	}

	private String[] setToken(OAuthToken oauthToken)
	{
		String[] data = new String[10];
		data[0] = oauthToken.getId();
		data[1] = oauthToken.getUserSignature() != null ? oauthToken.getUserSignature().getName() : null;
		data[2] = oauthToken.getClientId();
		data[3] = oauthToken.getClientSecret();
		data[4] = oauthToken.getRefreshToken();
		data[5] = oauthToken.getAccessToken();
		data[6] = oauthToken.getGrantToken();
		data[7] = oauthToken.getExpiresIn();
		data[8] = oauthToken.getRedirectURL();
		data[9] = oauthToken.getAPIDomain();
		return data;
	}

	private String generateId(List<String[]> allContents)
	{
		int maxValue = 0;
		if (allContents.size() > 1)
		{
			for (int index = 1; index < allContents.size(); index++)
			{
				String[] nextRecord = allContents.get(index);
				if (nextRecord.length > 1 && nextRecord[0] != null && nextRecord[0].length() > 0)
				{
					if (maxValue < Integer.parseInt(nextRecord[0]))
					{
						maxValue = Integer.parseInt(nextRecord[0]);
					}
				}
			}
		}
		return String.valueOf(maxValue + 1);
	}

	public boolean areAllObjectsNull(Object... objects)
	{
		for (Object o : objects)
		{
			if (o != null)
			{
				return false;
			}
		}
		return true;
	}
}
