# Security Responsibilities and SDK Usage
Zoho CRM Java SDK is fully open source, enabling developers to customize, configure, and integrate it according to their application requirements. The SDK operates within the security context of the integrating application. Developers are responsible for validating inputs and ensuring that data, OAuth tokens, and other credentials are handled securely.

The SDK provides interfaces and implementations for OAuth token persistence, which are intended to be used within the application's trusted server-side environment. Developers should ensure that these components are not directly exposed to untrusted or unauthenticated inputs and should use appropriate secure storage mechanisms for production deployments.

The security of an application therefore depends on how the SDK is integrated and configured within that application. Developers are responsible for implementing appropriate authentication, authorization, input validation, access controls, and secure storage practices.

Issues resulting from application-level implementation, configuration, or misuse of the SDK do not, by themselves, constitute security vulnerabilities in the SDK.

# ZOHO CRM JAVA SDK 8.0 for API version 8

The Java SDK for Zoho CRM allows developers to easily create Java applications that can be integrated with Zoho CRM. This SDK serves as a wrapper for the REST APIs, making it easier to access and utilize the services of Zoho CRM. 
Authentication to access the CRM APIs is done through OAuth2.0, and the authentication process is streamlined through the use of the Java SDK. The grant and access/refresh tokens are generated and managed within the SDK code, eliminating the need for manual handling during data synchronization between Zoho CRM and the client application.

This repository includes the JAVA SDK for API v8 of Zoho CRM. Check [Versions](https://github.com/zoho/zohocrm-java-sdk-8.0/releases) for more details on the versions of SDK released for this API version.

License
=======

    Copyright (c) 2021, ZOHO CORPORATION PRIVATE LIMITED 
    All rights reserved. 

    Licensed under the Apache License, Version 2.0 (the "License"); 
    you may not use this file except in compliance with the License. 
    You may obtain a copy of the License at 
    
        http://www.apache.org/licenses/LICENSE-2.0 
    
    Unless required by applicable law or agreed to in writing, software 
    distributed under the License is distributed on an "AS IS" BASIS, 
    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. 
    See the License for the specific language governing permissions and 
    limitations under the License.

## Latest Version
- [7.0.0](/versions/7.0.0/README.md)
    - Fixed an SQL injection issue in `DBStore` token updates. Token values are now passed as query parameters.
    - `DBStore` connections now use SSL by default (`REQUIRED` mode). If your MySQL server does not support SSL, connections will fail unless you set `.sslMode("DISABLED")`.
    - Added the `sslMode` method to `DBStore.Builder`. Allowed values are `DISABLED`, `PREFERRED`, `REQUIRED`, `VERIFY_CA` and `VERIFY_IDENTITY`; any other value throws `IllegalArgumentException`.
    - `DBStore` table names may now contain only letters, digits and underscores. Other names throw `IllegalArgumentException`.
    - Fixed an issue where saving a new token in `DBStore` could overwrite an existing one once token IDs reached 10.
    - `DBStore` now retries with a new ID, up to 5 attempts in total, when concurrent saves generate the same token ID.
    - Fixed an issue in `FileStore` where concurrent saves could overwrite each other's tokens. The token file is now locked during reads and writes, across threads and processes.

- [6.0.0](/versions/6.0.0/README.md)
    - Fixed a security issue where API requests did not verify that the server's SSL certificate matched the host name. Requests with a mismatched certificate now fail.

- [5.0.0](/versions/5.0.0/README.md)
    - Handled content-type is null in CommonAPIHandler class. 

- [4.0.0](/versions/4.0.0/README.md)
    - Updated dependencies to their latest versions.
    - Improved error handling and logging mechanisms.
    - Handled SDK utils and API connectors.
    - Improved DB store query handling.
    - Fixed an issue with the Blueprint update API response.
    - Blueprint Field class `validationRule` field datatype changed (String to Object).
    - BulkWrite `BodyWrapper` class `fileType` field datatype changed (Choice to String).
    - BulkWrite `JobDetail` class `fileType` field datatype changed (Choice to String).
    - BulkRead `Query` class `fileType` field datatype changed (Choice to String).
    - Modules `GetModulesParam` class `STATUS` field datatype changed (Choice to String).
    - Added new `trigger` field in Notes `BodyWrapper` class.
    - Notifications class `deleteEvents` field datatype changed (Choice to String).
    - Modules `DeleteNotificationParam` class `CHANNEL_IDS` field datatype changed (Long to String).
    - Profiles and `MinifiedProfile` class `delete` field datatype changed (Boolean to `Delete` class).
    - Added new `applyFeatureExecution`, `applyValidationRule`, `applyFunctionValidationRule`, and `skipFeatureExecution` fields in Record `BodyWrapper` class.
    - Tags class `colorCode` field datatype changed (Choice to String).
    - Users `CountWrapper` class `count` field datatype changed (Long to Integer).
    - Users `GetUsersParam` class `TYPE` field datatype changed (Choice to String).
    - Webforms `Abtesting` class `id` field datatype changed (Long to String).
    - Webforms `AcknowledgeVisitor` class `templateId` field datatype changed (Long to String).
    - Webforms `AssignmentRule` class `id` field datatype changed (Long to String).
    - Webforms `Layout` class `id` field datatype changed (Long to String).
    - Webforms `Module` class `id` field datatype changed (Long to String).
    - Webforms `Owner` class `id` field datatype changed (Long to String).
    - Webforms `Tags` class `id` field datatype changed (Long to String).
    - Webforms `Users` class `id` field datatype changed (Long to String).
    - Webforms `Users` `acknowledgeVisitor` field datatype changed (AcknowledgeVisitors to AcknowledgeVisitor).
    - Removed `updateWebForms` method from the `WebformsOperations` class.

- [3.0.0](/versions/3.0.0/README.md)
    - Handled text/plain content-type in Downloader class. 

- [2.0.0](/versions/2.0.0/README.md)
    - New fields have been added to the History Tracking Fields API. 
    - Fixed the issue with the inventory mass conversion status API.

- [1.0.0](/versions/1.0.0/README.md)

    - Java SDK upgraded to support v8 APIs.

    - Java SDK improved to support the following new APIs

      - [Get Related Records Count of a Record](https://www.zoho.com/crm/developer/docs/api/v8/get-related-records-count.html)
      - [Calls Preference](https://www.zoho.com/crm/developer/docs/api/v8/get-calls-preferences.html)
      - [Record-Level Sharing of Emails](https://www.zoho.com/crm/developer/docs/api/v8/share-emails.html)
      - [Data Sharing Rules API](https://www.zoho.com/crm/developer/docs/api/v8/data-sharing-rules.html)
      - [Get Rich Text Fields API](https://www.zoho.com/crm/developer/docs/api/v8/get-rich-text-fields.html)


For older versions, please [refer](https://github.com/zoho/zohocrm-java-sdk-8.0/releases).


## Including the SDK in your project
You can include the SDK to your project using:
- Maven
- [Gradle](/versions/7.0.0/README.md#including-the-sdk-in-your-project)
- [Download SDK jar](https://maven.zohodl.com/com/zoho/crm/zohocrm-java-sdk-8-0/7.0.0/zohocrm-java-sdk-8-0-7.0.0.jar)

For including the latest [version](https://github.com/zoho/zohocrm-java-sdk-8.0/releases/tag/7.0.0) using Maven, include the following in your **pom.xml** file, which will get created once your **Java** project is created using Maven.

    ```xml
    <repositories>
        <repository>
            <id>zohocrm-java-sdk-8-0</id>
            <url>https://maven.zohodl.com</url>
        </repository>
    </repositories>
    <dependencies>
        <dependency>
            <groupId>com.zoho.crm</groupId>
            <artifactId>zohocrm-java-sdk-8-0</artifactId>
            <version>7.0.0</version>
        </dependency>
    </dependencies>
    ```

---

**NOTE** 

> - The **access and refresh tokens are environment-specific and domain-specific**. When you handle various environments and domains such as **Production**, **Sandbox**, or **Developer** and **IN**, **CN**, **US**, **EU**, **JP**, or **AU**, respectively, you must use the access token and refresh token generated only in those respective environments and domains. The SDK throws an error, otherwise.
For example, if you generate the tokens for your Sandbox environment in the CN domain, you must use only those tokens for that domain and environment. You cannot use the tokens generated for a different environment or a domain.

> - For **Deals - Contact Roles API and Records API**, you will need to provide the **ZohoCRM.settings.fields.ALL** scope along with the **ZohoCRM.modules.ALL** scope while generating the OAuthtoken. Otherwise, the system returns the **OAUTH-SCOPE-MISMATCH** error.

> - For **Related Records API**, the scopes required for generating OAuthtoken are **ZohoCRM.modules.ALL**, **ZohoCRM.settings.fields.ALL** and **ZohoCRM.settings.related_lists.ALL**. Otherwise, the system returns the **OAUTH-SCOPE-MISMATCH** error.

> - For **Mass Convert API**, you will need to provide the **ZohoCRM.settings.fields.ALL** scope along with the **ZohoCRM.mass_convert.leads.CREATE** and **ZohoCRM.mass_convert.leads.READ** scope while generating the OAuthtoken. Otherwise, the system returns the **OAUTH-SCOPE-MISMATCH** error.

---

For more details, kindly refer [here](/versions/7.0.0/README.md).
