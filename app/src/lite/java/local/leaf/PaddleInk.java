// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

/** Lite never opens the model, even if Full preferences survive an upgrade. */
final class PaddleInk implements AutoCloseable {
  static final boolean AVAILABLE = false;

  void load(java.io.InputStream model, java.io.InputStream labels) {
    throw new UnsupportedOperationException();
  }

  InkScores recognize(java.util.List<float[]> input) {
    throw new UnsupportedOperationException();
  }

  public void close() {}
}
