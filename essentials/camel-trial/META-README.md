# Direct Meta publisher (Windsor-independent trial)

Uses Apache Camel's HTTP component and the official Graph API Page feed endpoint. No Windsor, new subscription, or hosting dependency is involved in this code. Meta requirements: a Page access token with required Page publishing permissions and the appropriate Page role. The Graph API version is v27.0 per official Page Feed documentation at time of writing: https://developers.facebook.com/docs/graph-api/reference/page/feed/ . Verify the version and permission configuration for your app before deployment.

## Run (JDK 21, Maven)

`mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java -Dexec.mainClass=gaem.MetaPublisher -Dexec.args=self-test`

Prepare and review one post with `prepare PAGE_ID MESSAGE_FILE`; it reports the exact content and SHA-256 approval binding to Page ID and message. Only an authorized operator should run `publish PAGE_ID MESSAGE_FILE APPROVED_HASH RECEIPT_DIRECTORY` after checking the exact Page and message. Inject META_PAGE_ACCESS_TOKEN securely as an environment variable, not in command line, file or source code. The receipt directory must be persistent, private and shared for the operator running this client. There is no automatic retry: the receipt is reserved atomically before an attempt, and an ambiguous result must be reconciled against the Page before any retry. The hash is a local review binding, not authentication or a substitute for an authenticated approval service. Do not expose this command as a public service. Do not enable HTTP request/header tracing or log credentials.

## Verified in trial

Four tests passed on 2026-12-17: missing approval blocked; absent token blocked; local receiving server verified the HTTP method, Page feed path, form payload and bearer header; duplicate attempt blocked. The provider reply was a simulated post ID. No Facebook Page was accessed or published to. A full production implementation still requires authorized Meta credentials, protected deployment, Page/account verification, durable audit storage and integration tests with the actual Page. The first implementation covers text-only Page posts, not groups, personal profiles, Instagram or other networks.
