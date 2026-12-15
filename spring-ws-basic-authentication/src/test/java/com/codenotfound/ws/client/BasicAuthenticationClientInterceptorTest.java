package com.codenotfound.ws.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.io.IOException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.ws.client.WebServiceIOException;
import org.springframework.ws.transport.HeadersAwareSenderWebServiceConnection;
import org.springframework.ws.transport.WebServiceConnection;
import org.springframework.ws.transport.context.DefaultTransportContext;
import org.springframework.ws.transport.context.TransportContextHolder;

class BasicAuthenticationClientInterceptorTest {

  private final BasicAuthenticationClientInterceptor interceptor =
      new BasicAuthenticationClientInterceptor("codenotfound", "p455w0rd");

  @AfterEach
  void clearTransportContext() {
    TransportContextHolder.setTransportContext(null);
  }

  @Test
  void testHandleRequestAddsAuthorizationHeader() throws IOException {
    HeadersAwareSenderWebServiceConnection connection =
        mock(HeadersAwareSenderWebServiceConnection.class);
    TransportContextHolder.setTransportContext(new DefaultTransportContext(connection));

    assertThat(interceptor.handleRequest(null)).isTrue();

    verify(connection).addRequestHeader("Authorization", "Basic Y29kZW5vdGZvdW5kOnA0NTV3MHJk");
  }

  @Test
  void testHandleRequestSkipsConnectionWithoutHeaders() {
    // for example the connection of a MockWebServiceServer
    TransportContextHolder
        .setTransportContext(new DefaultTransportContext(mock(WebServiceConnection.class)));

    assertThat(interceptor.handleRequest(null)).isTrue();
  }

  @Test
  void testHandleRequestWhenAddingHeaderFails() throws IOException {
    HeadersAwareSenderWebServiceConnection connection =
        mock(HeadersAwareSenderWebServiceConnection.class);
    doThrow(new IOException("connection closed")).when(connection).addRequestHeader(anyString(),
        anyString());
    TransportContextHolder.setTransportContext(new DefaultTransportContext(connection));

    assertThatThrownBy(() -> interceptor.handleRequest(null))
        .isInstanceOf(WebServiceIOException.class)
        .hasMessage("Unable to add the Authorization header");
  }
}
