# Essentials: read-only catalog integration trial

This standalone development experiment uses Apache Camel 4.14.0 to read the public KeyOSX works API via HTTPS, and Node.js to generate a deterministic inventory of components. It does not write to the live catalog, publish anything, use credentials, or require an extra hosting plan. It does not establish that each catalog entry is operational. It is not a permanent gateway.

## Run (full JDK 21, Maven, Node 20+)

From this directory:

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java -Dexec.mainClass=gaem.CatalogRead -Dexec.args=catalog.json
node audit-catalog.mjs catalog.json
```

The Java reader supports an optional HTTPS_PROXY defined as an HTTP proxy. TLS certificate verification must remain enabled. Do not commit raw catalog snapshots, credentials or runtime-specific trust stores. In the trial environment, Maven fetched the dependencies; Java sources were compiled with ECJ 3.40.0 and run using Java 21 because javac was absent. The actual live API returned HTTP 200 on 2026-12-17, with 83 records; the Node script ran successfully. This experiment is separate from the production server.
