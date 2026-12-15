package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import javax.xml.datatype.DatatypeFactory;

import org.example.ticketagent.ObjectFactory;
import org.example.ticketagent.TListFlights;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webservices.client.WebServiceTemplateBuilder;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.client.support.interceptor.ClientInterceptor;
import org.springframework.ws.client.support.interceptor.ClientInterceptorAdapter;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.soap.client.SoapFaultClientException;

import com.codenotfound.ws.client.TicketAgentClient;
import com.codenotfound.ws.security.EncryptionInterceptorFactory;

import jakarta.xml.bind.JAXBElement;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
@ExtendWith(OutputCaptureExtension.class)
class SpringWsApplicationTest {

  // a free port instead of 8080, so the test also runs when something else uses port 8080
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  private static final String URI = "http://localhost:" + PORT + "/codenotfound/ws/ticketagent";

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Autowired
  private WebServiceTemplateBuilder webServiceTemplateBuilder;

  @Autowired
  private Jaxb2Marshaller jaxb2Marshaller;

  @Autowired
  private SslBundles sslBundles;

  @Test
  void testListFlights() {
    assertThat(ticketAgentClient.listFlights("Brussels", "Paris", LocalDate.of(2027, 1, 15)))
        .containsExactly(BigInteger.valueOf(101));
  }

  @Test
  void testRequestIsEncrypted() {
    // records the request after it is encrypted, as it goes over the network
    ByteArrayOutputStream sentRequest = new ByteArrayOutputStream();
    ClientInterceptor recordRequest = new ClientInterceptorAdapter() {
      @Override
      public boolean handleRequest(MessageContext messageContext) {
        try {
          messageContext.getRequest().writeTo(sentRequest);
        } catch (IOException e) {
          throw new UncheckedIOException(e);
        }
        return true;
      }
    };
    WebServiceTemplate webServiceTemplate = webServiceTemplateBuilder
        .setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .interceptors(EncryptionInterceptorFactory.create(sslBundles.getBundle("client"), "server",
            "{Content}{http://example.org/TicketAgent.xsd}listFlightsRequest"), recordRequest)
        .build();

    JAXBElement<?> response =
        (JAXBElement<?>) webServiceTemplate.marshalSendAndReceive(URI, listFlightsRequest());

    assertThat(response.getName().getLocalPart()).isEqualTo("listFlightsResponse");
    // the root element is still readable, its content is not
    assertThat(sentRequest.toString(StandardCharsets.UTF_8)).contains("listFlightsRequest")
        .contains("EncryptedData").doesNotContain("Brussels");
  }

  @Test
  void testListFlightsWithoutEncryption(CapturedOutput output) {
    // a WebServiceTemplate without the security interceptor
    WebServiceTemplate webServiceTemplate = webServiceTemplateBuilder
        .setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller).build();

    assertThatThrownBy(() -> webServiceTemplate.marshalSendAndReceive(URI, listFlightsRequest()))
        .isInstanceOf(SoapFaultClientException.class).hasMessage("Security processing failed");
    // the server only logs the reason
    assertThat(output).contains("Could not validate request: No WS-Security header found");
  }

  private static JAXBElement<TListFlights> listFlightsRequest() {
    ObjectFactory factory = new ObjectFactory();
    TListFlights tListFlights = factory.createTListFlights();
    tListFlights.setStartCity("Brussels");
    tListFlights.setEndCity("Paris");
    tListFlights.setTravelDate(
        DatatypeFactory.newDefaultInstance().newXMLGregorianCalendar("2027-01-15"));
    return factory.createListFlightsRequest(tListFlights);
  }
}
