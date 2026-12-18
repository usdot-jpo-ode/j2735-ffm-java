/*
   Copyright (C) 2026 LEIDOS.

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
*/
package j2735ffm;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.equalToIgnoringCase;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HexFormat;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Tests MessageFrameCodec with the CARMA build of libasnapplication.so (see carma/README.md), which
 * adds the CARMA Traffic Control Request (TCR, message ID 244) and Traffic Control Message (TCM, 245).
 *
 * <p>Runs only when CARMA_LIBASNAPPLICATION is set to the path of that library, as the CARMA
 * workflow does. The library in src/test/resources has no TCR or TCM, so these tests are skipped
 * in the normal build.
 */
@Slf4j
@EnabledIfEnvironmentVariable(named = MessageFrameCodecCarmaTest.LIBRARY_ENV, matches = ".+")
public class MessageFrameCodecCarmaTest {

  static final String LIBRARY_ENV = "CARMA_LIBASNAPPLICATION";
  static final HexFormat HEX = HexFormat.of();

  static MessageFrameCodec codec;
  static byte[] tcrUper;
  static String tcmXer;

  @BeforeAll
  public static void setup() throws IOException {
    Path libPath = Path.of(System.getenv(LIBRARY_ENV));
    log.info("Loading CARMA library {}", libPath);
    codec = new MessageFrameCodec(262144L, 8192L, 256L, libPath);
    tcrUper = HEX.parseHex(readSample("tcr_uper.hex").strip());
    tcmXer = readSample("tcm_xer.xml").strip();
  }

  static String readSample(String name) throws IOException {
    try (InputStream in = MessageFrameCodecCarmaTest.class.getClassLoader()
        .getResourceAsStream("j2735ffm/carma/" + name)) {
      if (in == null) {
        throw new IOException("Sample not found: " + name);
      }
      return IOUtils.toString(in, StandardCharsets.UTF_8);
    }
  }

  @Test
  public void testTcrUperToXer() {
    String xer = codec.uperToXer(tcrUper);
    log.info("TCR XER: {}", xer);
    assertThat(xer, containsString("<messageId>244</messageId>"));
    assertThat(xer, containsString("<tcrV01>"));
    assertThat(xer, containsString("<reqid>D0E0C6E650394C06</reqid>"));
  }

  @Test
  public void testTcrRoundTrip() {
    byte[] uper = codec.xerToUper(codec.uperToXer(tcrUper));
    assertThat(HEX.formatHex(uper), equalTo(HEX.formatHex(tcrUper)));
  }

  @Test
  public void testTcmXerToUperAndBack() {
    byte[] uper = codec.xerToUper(tcmXer);
    log.info("TCM UPER: {} bytes", uper.length);
    String xer = codec.uperToXer(uper);
    assertThat(xer, containsString("<messageId>245</messageId>"));
    assertThat(xer, containsString("<tcmV01>"));
    // The decoder writes hex IDs in upper case, so compare ignoring case.
    assertThat(xer, equalToIgnoringCase(tcmXer));
  }

  @Test
  public void testTcmWith200PathNodes() {
    String xml = tcmWithNodes(200);
    byte[] uper = codec.xerToUper(xml);
    assertThat(codec.uperToXer(uper), containsString("<tcmV01>"));
  }

  @Test
  public void testBadTcmIsRefused() {
    assertThrows(RuntimeException.class,
        () -> codec.xerToUper("<MessageFrame><messageId>245</messageId></MessageFrame>"));
  }

  /** The sample TCM with its nodes list replaced by count path nodes. */
  static String tcmWithNodes(int count) {
    int start = tcmXer.indexOf("<nodes>") + "<nodes>".length();
    int end = tcmXer.indexOf("</nodes>");
    String nodes = "<PathNode><x>10</x><y>5</y></PathNode>".repeat(count);
    return tcmXer.substring(0, start) + nodes + tcmXer.substring(end);
  }
}
