package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;

import org.example.ticketagent.ObjectFactory;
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
import org.springframework.ws.soap.saaj.SaajSoapMessage;

import com.codenotfound.ws.client.TicketAgentClient;
import com.codenotfound.ws.security.SignatureInterceptorFactory;

import jakarta.xml.soap.SOAPException;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
@ExtendWith(OutputCaptureExtension.class)
class SpringWsApplicationTest {

  // a free port instead of 8080, so the test also runs when something else uses port 8080
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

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
    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));
  }

  @Test
  void testListFlightsWithoutSignature(CapturedOutput output) {
    // a WebServiceTemplate without the security interceptor
    WebServiceTemplate webServiceTemplate = webServiceTemplateBuilder
        .setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller).build();
    ObjectFactory factory = new ObjectFactory();

    assertThatThrownBy(() -> webServiceTemplate.marshalSendAndReceive(
        "http://localhost:" + PORT + "/codenotfound/ws/ticketagent",
        factory.createListFlightsRequest(factory.createTListFlights())))
        .isInstanceOf(SoapFaultClientException.class).hasMessage("Security processing failed");
    // the server only logs the reason
    assertThat(output).contains("Could not validate request: No WS-Security header found");
  }

  @Test
  void testListFlightsWithChangedMessage(CapturedOutput output) {
    // changes the request after it is signed, like an attacker between client and server
    ClientInterceptor changeRequest = new ClientInterceptorAdapter() {
      @Override
      public boolean handleRequest(MessageContext messageContext) {
        try {
          ((SaajSoapMessage) messageContext.getRequest()).getSaajMessage().getSOAPBody()
              .getFirstChild().setTextContent("changed");
        } catch (SOAPException e) {
          throw new IllegalStateException(e);
        }
        return true;
      }
    };
    WebServiceTemplate webServiceTemplate = webServiceTemplateBuilder
        .setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .interceptors(SignatureInterceptorFactory.create(sslBundles.getBundle("client")),
            changeRequest)
        .build();
    ObjectFactory factory = new ObjectFactory();

    assertThatThrownBy(() -> webServiceTemplate.marshalSendAndReceive(
        "http://localhost:" + PORT + "/codenotfound/ws/ticketagent",
        factory.createListFlightsRequest(factory.createTListFlights())))
        .isInstanceOf(SoapFaultClientException.class).hasMessage("Security processing failed");
    assertThat(output)
        .contains("Could not validate request: The signature or decryption was invalid");
  }
}
