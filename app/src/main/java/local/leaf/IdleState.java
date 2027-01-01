// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.time.*;
import java.util.*;

final class IdleState {
  final IdleTemplate.Frame frame = new IdleTemplate.Frame(ZonedDateTime.now(), 0);
  long day = Long.MIN_VALUE, monday = Long.MIN_VALUE;

  void advance(ZonedDateTime now, long count) {
    frame.now = now;
    long d = now.toLocalDate().toEpochDay(), w = d - now.getDayOfWeek().getValue() + 1;
    if (day != d) {
      frame.values.put("today", 0L);
      day = d;
    }
    if (monday != w) {
      frame.values.put("week", 0L);
      monday = w;
    }
    if (count > 0) {
      for (String k : new String[] {"today", "week", "total"})
        frame.values.put(k, frame.get(k) + count);
    }
    frame.values.put("chars", count);
  }
}
