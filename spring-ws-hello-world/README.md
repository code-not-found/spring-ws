# Spring WS Hello World Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-hello-world/)._

In this tutorial, you're going to learn how to create a [Spring Web Services](https://spring.io/projects/spring-ws) _Hello World_ example that uses [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/). Starting from a WSDL file, you will build both a SOAP web service **endpoint** (the provider) and a **client** (the consumer), and you will verify the whole flow with an automated test.

So if you're a Spring WS beginner, **you'll love this guide**.

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## What is Spring WS?

Spring Web Services (Spring-WS) is a Spring project focused on creating **document-driven web services**. It facilitates contract-first [SOAP](https://en.wikipedia.org/wiki/SOAP) service development, and allows for a number of ways to manipulate [XML](https://en.wikipedia.org/wiki/XML) payloads.

In this example, the client and the endpoint live in the same application, so a single test can call the web service end to end. In a real project they usually run in different applications: the code is organized so that you can easily take only the [endpoint](#creating-the-endpoint-provider) or only the [client](#creating-the-client-consumer) part.

```mermaid
flowchart TD
    A[HelloWorldClient] -->|Person| B[WebServiceTemplate]
    B -->|SOAP request over HTTP| C[MessageDispatcherServlet]
    C -->|Person| D[HelloWorldEndpoint]
    D -->|Greeting| C
    C -->|SOAP response| B
    B -->|Greeting| A
```

## Building a Contract First SOAP Web Service

Spring WS is **contract-first only**: you start from a contract definition (an XSD or a WSDL), and generate the Java code from it.

In this example we start from the below `helloworld.wsdl` file. It defines a Hello World service that takes a person's first and last name as input, and returns a greeting.

```xml
<?xml version="1.0"?>
<wsdl:definitions name="HelloWorld" targetNamespace="http://codenotfound.com/services/helloworld" xmlns:tns="http://codenotfound.com/services/helloworld"
  xmlns:types="http://codenotfound.com/types/helloworld" xmlns:soap="http://schemas.xmlsoap.org/wsdl/soap/" xmlns:wsdl="http://schemas.xmlsoap.org/wsdl/">

  <wsdl:types>
    <xsd:schema targetNamespace="http://codenotfound.com/types/helloworld" xmlns:xsd="http://www.w3.org/2001/XMLSchema" elementFormDefault="qualified"
      attributeFormDefault="unqualified" version="1.0">

      <xsd:element name="person">
        <xsd:complexType>
          <xsd:sequence>
            <xsd:element name="firstName" type="xsd:string" />
            <xsd:element name="lastName" type="xsd:string" />
          </xsd:sequence>
        </xsd:complexType>
      </xsd:element>

      <xsd:element name="greeting">
        <xsd:complexType>
          <xsd:sequence>
            <xsd:element name="greeting" type="xsd:string" />
          </xsd:sequence>
        </xsd:complexType>
      </xsd:element>
    </xsd:schema>
  </wsdl:types>

  <wsdl:message name="SayHelloInput">
    <wsdl:part name="person" element="types:person" />
  </wsdl:message>

  <wsdl:message name="SayHelloOutput">
    <wsdl:part name="greeting" element="types:greeting" />
  </wsdl:message>

  <wsdl:portType name="HelloWorld_PortType">
    <wsdl:operation name="sayHello">
      <wsdl:input message="tns:SayHelloInput" />
      <wsdl:output message="tns:SayHelloOutput" />
    </wsdl:operation>
  </wsdl:portType>

  <wsdl:binding name="HelloWorld_SoapBinding" type="tns:HelloWorld_PortType">
    <soap:binding style="document" transport="http://schemas.xmlsoap.org/soap/http" />
    <wsdl:operation name="sayHello">
      <soap:operation soapAction="http://codenotfound.com/services/helloworld/sayHello" />
      <wsdl:input>
        <soap:body use="literal" />
      </wsdl:input>
      <wsdl:output>
        <soap:body use="literal" />
      </wsdl:output>
    </wsdl:operation>
  </wsdl:binding>

  <wsdl:service name="HelloWorld_Service">
    <wsdl:documentation>Hello World service</wsdl:documentation>
    <wsdl:port name="HelloWorld_Port" binding="tns:HelloWorld_SoapBinding">
      <soap:address location="http://localhost:8080/codenotfound/ws/helloworld" />
    </wsdl:port>
  </wsdl:service>

</wsdl:definitions>
```

## General Project Overview

Tools used:

* Spring WS 5.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

Our project has the following directory structure:

```text
spring-ws-hello-world
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound
    │   │   ├── SpringWsApplication.java
    │   │   └── ws
    │   │       ├── client
    │   │       │   ├── ClientConfig.java
    │   │       │   └── HelloWorldClient.java
    │   │       └── endpoint
    │   │           └── HelloWorldEndpoint.java
    │   └── resources
    │       ├── application.yml
    │       └── wsdl
    │           └── helloworld.wsdl
    └── test
        └── java/com/codenotfound
            └── SpringWsApplicationTest.java
```

## Maven Setup

We build and run our example using **Maven**. You do not need to install it: the project contains the [Maven wrapper](https://maven.apache.org/tools/wrapper/) (`mvnw` and `mvnw.cmd`) that downloads the right Maven version for you. The only thing you need is a **JDK**. This example uses **Java 25**, the current long-term support (LTS) release. You can download a free, open source build from [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=25).

> [!NOTE]
> Spring Boot 4 runs on Java 17 and higher. If you are not on Java 25 yet, change the `java.version` property in the `pom.xml` to the version you have installed (for example `17` or `21`). The example builds and its tests pass on Java 17 as well.

Let's use [Spring Initializr](https://start.spring.io/) to generate our Maven project. The below link opens Spring Initializr with all the options of this example already filled in. The only dependency selected is **Spring Web Services**.

**[Open the pre-filled Spring Initializr form](https://start.spring.io/#!type=maven-project&language=java&platformVersion=4.2.1&packaging=jar&jvmVersion=25&groupId=com.codenotfound&artifactId=spring-ws-hello-world&name=spring-ws-hello-world&description=Spring%20WS%20Hello%20World%20Example&packageName=com.codenotfound&dependencies=web-services)**

Click `Generate` to generate and download the Spring Boot project template. At the root of the project, you'll find a `pom.xml` file which is the XML representation of the Maven project.

To avoid having to manage the version compatibility of the different Spring dependencies, we inherit the defaults from the `spring-boot-starter-parent` parent POM.

The generated project contains [Spring Boot Starters](https://docs.spring.io/spring-boot/reference/using/build-systems.html#using.build-systems.starters) that manage the different Spring dependencies:

* `spring-boot-starter-webservices` brings in Spring WS, an embedded Tomcat web server and the Spring Boot auto-configuration for both.
* `spring-boot-starter-webservices-test` is a test-scoped starter. It includes the libraries to test Spring Boot applications ([JUnit](https://junit.org/), [AssertJ](https://assertj.github.io/doc/) and [Mockito](https://site.mockito.org/)) and the Spring WS test support.

We want to use the `person` and `greeting` elements, defined in the `types` section of the WSDL, as Java classes in our code. We add the [JAXB Maven plugin](https://github.com/highsource/jaxb-tools) (`jaxb-maven-plugin`) to generate them. It looks for WSDL files in the `schemaDirectory`, and generates the classes during the `generate-sources` phase, so before the code is compiled.

In the plugins section, you'll also find the [Spring Boot Maven Plugin](https://docs.spring.io/spring-boot/maven-plugin/): `spring-boot-maven-plugin`. It allows us to build a single, runnable "uber-jar". This is a convenient way to execute and transport code. Also, the plugin allows you to start the example via a Maven command.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>

  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.1</version>
    <relativePath /> <!-- lookup parent from repository -->
  </parent>

  <groupId>com.codenotfound</groupId>
  <artifactId>spring-ws-hello-world</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>spring-ws-hello-world</name>
  <description>Spring WS Hello World Example</description>
  <url>https://github.com/code-not-found/spring-ws/tree/master/spring-ws-hello-world</url>

  <properties>
    <java.version>25</java.version>
    <jaxb-maven-plugin.version>4.0.16</jaxb-maven-plugin.version>
  </properties>

  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-webservices</artifactId>
    </dependency>

    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-webservices-test</artifactId>
      <scope>test</scope>
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-maven-plugin</artifactId>
      </plugin>
      <plugin>
        <groupId>org.jvnet.jaxb</groupId>
        <artifactId>jaxb-maven-plugin</artifactId>
        <version>${jaxb-maven-plugin.version}</version>
        <executions>
          <execution>
            <goals>
              <goal>generate</goal>
            </goals>
          </execution>
        </executions>
        <configuration>
          <schemaDirectory>src/main/resources/wsdl</schemaDirectory>
          <schemaIncludes>
            <include>*.wsdl</include>
          </schemaIncludes>
        </configuration>
      </plugin>
    </plugins>
  </build>

  <profiles>
    <profile>
      <!-- hides JVM warnings in the test output that are not caused by our code: the Mockito agent
        being loaded dynamically and the class data sharing warning it causes -->
      <id>quiet-tests</id>
      <activation>
        <jdk>[24,)</jdk>
      </activation>
      <properties>
        <argLine>-Xshare:off -XX:+EnableDynamicAgentLoading</argLine>
      </properties>
    </profile>
  </profiles>

</project>
```

The `quiet-tests` profile at the bottom is not needed for Spring WS. On Java 24 and newer it passes two JVM options to the tests, which hide warnings that are not caused by our code: Mockito's agent being loaded dynamically, and the class data sharing warning that this causes. All examples in this repository contain it.

To trigger the code generation, open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw generate-sources
```

This generates the `Person` and `Greeting` classes (plus an `ObjectFactory`) in the `com.codenotfound.types.helloworld` package, under `target/generated-sources/xjc`. The package name is derived from the `http://codenotfound.com/types/helloworld` namespace of the schema. We will use these classes in the endpoint and the client of the SOAP service.

## Spring Boot Setup

We use Spring Boot so that we have a Spring WS application that you can "just run". Start by creating a `SpringWsApplication` class. It contains the `main()` method that uses Spring Boot's `SpringApplication.run()` to launch the application.

> [!NOTE]
> `@SpringBootApplication` is a convenience annotation that adds `@Configuration`, `@EnableAutoConfiguration`, and `@ComponentScan`.

For more information on Spring Boot, check the [Spring Boot getting started guide](https://spring.io/guides/gs/spring-boot/).

```java
package com.codenotfound;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SpringWsApplication {

  public static void main(String[] args) {
    SpringApplication.run(SpringWsApplication.class, args);
  }
}
```

Spring Boot **auto-configures Spring WS** for us. It enables the annotation-driven endpoints (what `@EnableWs` does in a plain Spring application) and registers Spring WS's `MessageDispatcherServlet`. This servlet receives the SOAP messages over HTTP and dispatches them to the endpoint that can handle them.

We configure the rest in an `application.yml` [YAML](https://yaml.org/) properties file under `src/main/resources`:

* `spring.webservices.path` is the path under which the `MessageDispatcherServlet` is available. The default is `/services`, we use `/codenotfound/ws`.
* `spring.webservices.wsdl-locations` tells Spring Boot where our WSDL files are. Spring Boot exposes each one under the above path, using its file name. Our WSDL is available at `http://localhost:8080/codenotfound/ws/helloworld.wsdl`.
* `app.helloworld.uri` is our own property: the address the client sends its requests to. It is built from `server.port` so that the test can start the server on another port (more on that in the test section).

```yaml
server:
  port: 8080

spring:
  webservices:
    # base path of the Spring WS servlet: all web services are available under this path
    path: /codenotfound/ws
    # WSDL files to expose, each one at <path>/<file name>
    wsdl-locations: classpath:/wsdl

app:
  helloworld:
    # address of the Hello World web service, used by the client
    uri: http://localhost:${server.port}/codenotfound/ws/helloworld

logging:
  level:
    root: WARN
    com.codenotfound: INFO
```

## Creating the Endpoint (Provider)

The server side of Spring WS is designed around **endpoints**. The `MessageDispatcherServlet` tries to match each incoming XML message with a method of one of the available endpoints. An endpoint is a simple POJO with a number of Spring WS annotations:

* `@Endpoint` registers the class with Spring WS as a candidate for processing incoming SOAP messages. It is also a `@Component`, so Spring finds it during component scanning.
* `@PayloadRoot` specifies which messages a method can handle: messages whose payload root element has the given `namespace` and local name (`localPart`). Here, these are `person` messages.
* `@RequestPayload` maps the incoming message to the method parameter: the JAXB `Person` class we generated earlier.
* `@ResponsePayload` maps the returned value, the JAXB `Greeting`, to the response message.

The implementation of the `sayHello()` method logs the name of the received `Person`, and uses it to create the `Greeting` that it returns.

```java
package com.codenotfound.ws.endpoint;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

import com.codenotfound.types.helloworld.Greeting;
import com.codenotfound.types.helloworld.Person;

@Endpoint
public class HelloWorldEndpoint {

  private static final String NAMESPACE_URI = "http://codenotfound.com/types/helloworld";

  private static final Logger LOGGER = LoggerFactory.getLogger(HelloWorldEndpoint.class);

  @PayloadRoot(namespace = NAMESPACE_URI, localPart = "person")
  @ResponsePayload
  public Greeting sayHello(@RequestPayload Person request) {
    LOGGER.info("Endpoint received person[firstName={},lastName={}]", request.getFirstName(),
        request.getLastName());

    Greeting response = new Greeting();
    response.setGreeting("Hello " + request.getFirstName() + " " + request.getLastName() + "!");

    LOGGER.info("Endpoint sending greeting='{}'", response.getGreeting());
    return response;
  }
}
```

## Creating the Client (Consumer)

The `WebServiceTemplate` is the core class for client-side web service access in Spring WS. It contains methods for sending requests and receiving responses. It can also marshal objects to XML before sending them, and unmarshal the response XML into an object again.

We use JAXB to marshal our `Person` into the request XML, and to unmarshal the response XML into a `Greeting`. For this we need a Spring `Jaxb2Marshaller`, configured with the context path: the package that contains the generated classes.

Spring Boot provides a `WebServiceTemplateBuilder` that we use to create the `WebServiceTemplate`. We give it the marshaller and the default URI of the service, which we read from the `app.helloworld.uri` property.

```java
package com.codenotfound.ws.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webservices.client.WebServiceTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;

@Configuration
public class ClientConfig {

  @Bean
  Jaxb2Marshaller jaxb2Marshaller() {
    Jaxb2Marshaller jaxb2Marshaller = new Jaxb2Marshaller();
    jaxb2Marshaller.setContextPath("com.codenotfound.types.helloworld");
    return jaxb2Marshaller;
  }

  @Bean
  WebServiceTemplate webServiceTemplate(WebServiceTemplateBuilder builder,
      Jaxb2Marshaller jaxb2Marshaller, @Value("${app.helloworld.uri}") String uri) {
    return builder.setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .setDefaultUri(uri).build();
  }
}
```

The client code is in the `HelloWorldClient` class. Its `sayHello()` method creates a `Person` from the first and last name it receives. The `WebServiceTemplate`, injected through the constructor, marshals it into a SOAP request and sends it to the Hello World service. The response is unmarshalled into a `Greeting`, of which the method returns the text.

```java
package com.codenotfound.ws.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;

import com.codenotfound.types.helloworld.Greeting;
import com.codenotfound.types.helloworld.Person;

@Component
public class HelloWorldClient {

  private static final Logger LOGGER = LoggerFactory.getLogger(HelloWorldClient.class);

  private final WebServiceTemplate webServiceTemplate;

  public HelloWorldClient(WebServiceTemplate webServiceTemplate) {
    this.webServiceTemplate = webServiceTemplate;
  }

  public String sayHello(String firstName, String lastName) {
    Person person = new Person();
    person.setFirstName(firstName);
    person.setLastName(lastName);

    LOGGER.info("Client sending person[firstName={},lastName={}]", person.getFirstName(),
        person.getLastName());

    Greeting greeting = (Greeting) webServiceTemplate.marshalSendAndReceive(person);

    LOGGER.info("Client received greeting='{}'", greeting.getGreeting());
    return greeting.getGreeting();
  }
}
```

## Testing the Web Service

The `SpringWsApplicationTest` starts the complete application, including the embedded Tomcat server, with `@SpringBootTest`. It contains two test cases:

* `testSayHello()` uses the `HelloWorldClient` to call the Hello World endpoint, and verifies that the response contains the expected greeting.
* `testWsdlIsExposed()` downloads the WSDL with Spring's `RestClient`, and checks that it is the Hello World WSDL.

With `WebEnvironment.DEFINED_PORT`, the server starts on the port in the `server.port` property. Instead of `8080`, which might be in use on your machine, we set this property to a free port with `@DynamicPropertySource`. As the client URI is built from `server.port`, the client automatically calls the right port.

> [!NOTE]
> We pick the free port once, in a static field. Spring calls the supplier passed to `registry.add()` each time the property is read: with `TestSocketUtils::findAvailableTcpPort` as supplier, the server and the client would each get a different port.

```java
package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;
import org.springframework.web.client.RestClient;

import com.codenotfound.ws.client.HelloWorldClient;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
class SpringWsApplicationTest {

  // a free port instead of 8080, so the test also runs when something else uses port 8080
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private HelloWorldClient helloWorldClient;

  @Value("${app.helloworld.uri}")
  private String uri;

  @Test
  void testSayHello() {
    assertThat(helloWorldClient.sayHello("John", "Doe")).isEqualTo("Hello John Doe!");
  }

  @Test
  void testWsdlIsExposed() {
    String wsdl = RestClient.create().get().uri(uri + ".wsdl").retrieve().body(String.class);

    assertThat(wsdl).contains("<wsdl:service name=\"HelloWorld_Service\">");
  }
}
```

In order to run the above test cases, open a command prompt in the project root folder and execute the following command:

```bash
./mvnw test
```

The result is a successful build during which the embedded Tomcat is started and the Hello World service is called:

```text
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v4.2.1)

2026-12-14T22:31:34.405+01:00  INFO 10724 --- [           main] c.codenotfound.SpringWsApplicationTest   : Started SpringWsApplicationTest in 1.303 seconds (process running for 2.129)
2026-12-14T22:31:34.794+01:00  INFO 10724 --- [           main] c.c.ws.client.HelloWorldClient           : Client sending person[firstName=John,lastName=Doe]
2026-12-14T22:31:34.940+01:00  INFO 10724 --- [io-49537-exec-1] c.c.ws.endpoint.HelloWorldEndpoint       : Endpoint received person[firstName=John,lastName=Doe]
2026-12-14T22:31:34.941+01:00  INFO 10724 --- [io-49537-exec-1] c.c.ws.endpoint.HelloWorldEndpoint       : Endpoint sending greeting='Hello John Doe!'
2026-12-14T22:31:34.958+01:00  INFO 10724 --- [           main] c.c.ws.client.HelloWorldClient           : Client received greeting='Hello John Doe!'
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.260 s -- in com.codenotfound.SpringWsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

## Running the Web Service

If you just want to start the application so that the endpoint is up and running, execute the following command:

```bash
./mvnw spring-boot:run
```

Open [http://localhost:8080/codenotfound/ws/helloworld.wsdl](http://localhost:8080/codenotfound/ws/helloworld.wsdl) in a browser to see the WSDL.

You can also call the service with any SOAP client, for example [SoapUI](https://www.soapui.org/), or with a plain `curl` command:

```bash
curl -H "Content-Type: text/xml" -d '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:hel="http://codenotfound.com/types/helloworld"><soapenv:Header/><soapenv:Body><hel:person><hel:firstName>Jane</hel:firstName><hel:lastName>Doe</hel:lastName></hel:person></soapenv:Body></soapenv:Envelope>' http://localhost:8080/codenotfound/ws/helloworld
```

The endpoint answers with a SOAP response that contains the greeting:

```text
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/"><SOAP-ENV:Header/><SOAP-ENV:Body><ns2:greeting xmlns:ns2="http://codenotfound.com/types/helloworld"><ns2:greeting>Hello Jane Doe!</ns2:greeting></ns2:greeting></SOAP-ENV:Body></SOAP-ENV:Envelope>
```

In this getting started tutorial you learned how to create a SOAP web service endpoint and client from a WSDL with Spring WS and Spring Boot, and how to test them.

Next: learn how to make the WSDL also available at the `?wsdl` address that many SOAP tools expect, in the [Spring WS WSDL URL Redirect Example](../spring-ws-wsdl-url-redirect/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
