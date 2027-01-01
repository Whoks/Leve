// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import ai.onnxruntime.*;
import java.io.*;
import java.nio.FloatBuffer;
import java.util.*;

/** Confined to the handwriting worker. No network, file cache or stroke logging. */
final class PaddleInk implements AutoCloseable {
  static final boolean AVAILABLE = true;
  private OrtSession session;
  private OrtEnvironment env;
  private int[] labels;

  void load(InputStream model, InputStream dictionary) throws IOException, OrtException {
    int[] ids = new int[18385];
    DataInputStream in = new DataInputStream(new BufferedInputStream(dictionary));
    for (int i = 0; i < ids.length; i++) {
      int cp = in.readInt();
      if (Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN) ids[i] = cp;
    }
    if (in.read() != -1 || ids[582] != '好') throw new IOException("Invalid character index");
    byte[] bytes = new byte[16534782];
    new DataInputStream(model).readFully(bytes);
    env = OrtEnvironment.getEnvironment();
    try (OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
      options.setIntraOpNumThreads(1);
      options.setInterOpNumThreads(1);
      options.setSessionLogLevel(OrtLoggingLevel.ORT_LOGGING_LEVEL_ERROR);
      session = env.createSession(bytes, options);
    }
    labels = ids;
  }

  InkScores recognize(List<float[]> strokes) throws OrtException {
    float[] data = InkScores.raster(strokes);
    try (OnnxTensor x =
            OnnxTensor.createTensor(env, FloatBuffer.wrap(data), new long[] {1, 3, 48, 48});
        OrtSession.Result output = session.run(Collections.singletonMap("x", x))) {
      return InkScores.decode(((OnnxTensor) output.get(0)).getFloatBuffer(), labels);
    }
  }

  public void close() {
    if (session != null)
      try {
        session.close();
      } catch (OrtException ignored) {
      } finally {
        session = null;
      }
  }
}
