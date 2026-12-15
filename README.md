# Spring WS Tutorials

[![Build](https://github.com/code-not-found/spring-ws/actions/workflows/build.yml/badge.svg)](https://github.com/code-not-found/spring-ws/actions/workflows/build.yml)
[![CodeQL](https://github.com/code-not-found/spring-ws/actions/workflows/codeql.yml/badge.svg)](https://github.com/code-not-found/spring-ws/actions/workflows/codeql.yml)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=code-not-found_spring-ws&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=code-not-found_spring-ws)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=code-not-found_spring-ws&metric=coverage)](https://sonarcloud.io/summary/new_code?id=code-not-found_spring-ws)
[![MIT licensed](https://img.shields.io/badge/license-MIT-blue.svg)](./LICENSE)

Hands-on tutorials that get you up and running with [Spring Web Services](https://spring.io/projects/spring-ws) in record time.

Every tutorial is a **self-contained Maven project** with detailed explanations, working source code and tests that prove it works. The explanation lives in the `README.md` of each folder, right next to the code it describes. Everything is built and tested on every change with **Spring Boot 4.2**, **Spring WS 5.1** and **Java 25**.

> [!NOTE]
> The tutorials are being updated from Spring Boot 1.5 and 2.x to Spring Boot 4.2. The ones marked _Being updated_ below still contain the old code.

## What is Spring WS?

Spring Web Services (Spring-WS) is a Spring project focused on creating **document-driven web services**. It facilitates contract-first [SOAP](https://en.wikipedia.org/wiki/SOAP) service development, and allows for a number of ways to manipulate [XML](https://en.wikipedia.org/wiki/XML) payloads. With Spring Boot, the server and client side are auto-configured from a few properties.

## Tutorials

The tutorials are ordered as a learning path. If you are new to Spring WS, start at the top.

_Would you like to see another tutorial? [Open an issue](https://github.com/code-not-found/spring-ws/issues)._

### Basics

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring WS Hello World Example](spring-ws-hello-world/README.md) | Create a SOAP web service endpoint and client from a WSDL, using Spring Boot auto-configuration | Up to date |
| [Spring WS WSDL URL Redirect Example](spring-ws-wsdl-url-redirect/README.md) | Make the WSDL available at the `?wsdl` address that many SOAP tools expect | Up to date |

### SOAP Headers

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring WS SOAPAction Header Example](spring-ws-soapaction-header/README.md) | Set the SOAPAction header on the client and route requests on it in the endpoint | Up to date |
| [Spring WS SOAP Header Example](spring-ws-soap-header/README.md) | Add a custom SOAP header to a request and read it in the endpoint | Up to date |

### Testing

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring WS Unit Test Example](spring-ws-unit-test/README.md) | Test a client and an endpoint with the Spring WS mock server and client, and test them end to end | Up to date |

### Client and Server Features

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring WS Log HTTP Headers Example](spring-ws-log-http-headers/README.md) | Log the HTTP headers of requests and responses with client and endpoint interceptors | Up to date |
| [Spring WS Client Timeout Example](spring-ws-client-timeout/README.md) | Set a connect and read timeout on the client, and handle the timeout | Up to date |
| [Spring WS Tolerant Reader Example](spring-ws-tolerant-reader/README.md) | Read only the data you need with XPath, so that client and endpoint keep working when the messages change | Being updated |

### Transport Security

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring WS Basic Authentication Example](spring-ws-basic-authentication/README.md) | Secure an endpoint with HTTP basic authentication and send the credentials from the client | Being updated |
| [Spring WS HTTPS Example](spring-ws-https/README.md) | Serve a web service over HTTPS and make the client trust the server certificate | Being updated |
| [Spring WS Mutual Authentication Example](spring-ws-mutual-authentication/README.md) | Make the client authenticate itself with a certificate as well (mutual TLS) | Being updated |

### WS-Security

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring WS Digital Signature Example](spring-ws-digital-signature/README.md) | Sign SOAP messages and verify the signature with WS-Security | Being updated |
| [Spring WS Encryption Example](spring-ws-encryption/README.md) | Encrypt and decrypt SOAP messages with WS-Security | Being updated |

## Requirements

* A JDK. The tutorials use **Java 25**, a free open source build is available from [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=25). Spring Boot 4 runs on Java 17 and higher, so an older JDK works if you change the `java.version` property in the `pom.xml`.
* Nothing else: every project contains the [Maven wrapper](https://maven.apache.org/tools/wrapper/), so you build it with `./mvnw verify` (`mvnw verify` on Windows). Run `./mvnw verify` in the repository root to build all tutorials at once.
* The tests start the web services in an embedded Tomcat server, so you do not need to install an application server.

## Looking for the old versions?

These tutorials used to target Spring Boot 1.5 and 2.x and Java 8. That code is still available under the [`legacy` tag](https://github.com/code-not-found/spring-ws/tree/legacy). Some projects there were left out of this version:

* The separate Apache HttpClient variants of the basic authentication, HTTPS, mutual authentication and timeout examples. They are merged into the tutorial they belonged to.
* The ticket agent and Eureka service registry examples, and the test projects based on SoapUI and Gatling. Testing is covered by the [Spring WS Unit Test Example](spring-ws-unit-test/README.md).

## References

* [Spring Web Services - Project](https://spring.io/projects/spring-ws)
* [Spring Web Services - Reference Documentation](https://docs.spring.io/spring-ws/docs/current/reference/html/)
* [Spring Boot - Web Services](https://docs.spring.io/spring-boot/reference/io/webservices.html)
* [GitHub - spring-projects/spring-ws](https://github.com/spring-projects/spring-ws)
* [Stack Overflow - Spring-WS Questions](https://stackoverflow.com/questions/tagged/spring-ws)
