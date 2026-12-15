package com.codenotfound.ws.interceptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.ws.WebServiceMessage;

@ExtendWith(OutputCaptureExtension.class)
class HttpLoggingUtilsTest {

  @Test
  void testLogMessageWhenWritingFails(CapturedOutput output) throws IOException {
    WebServiceMessage message = mock(WebServiceMessage.class);
    doThrow(new IOException("connection reset")).when(message).writeTo(any(OutputStream.class));

    HttpLoggingUtils.logMessage("Client Request Message", message);

    assertThat(output).contains("Unable to log HTTP message.", "connection reset");
  }
}
