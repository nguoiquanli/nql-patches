// SPDX-License-Identifier: GPL-3.0-only
package cv.nguoiquanli.fbbg;

import java.util.Locale;
import java.util.Objects;

/** Admission applies to media controls only. Facebook still owns inline autoplay. */
final class PlaybackPolicy {
  static boolean preview(String origin) {
    if (origin == null) return false;
    String s = origin.toLowerCase(Locale.ROOT);
    return s.contains("preview") || s.contains("feed_unit") || s.contains("tray")
        || s.contains("carousel") || s.contains("thumbnail") || s.contains("inline")
        || s.contains("story") || s.contains("stories") || s.contains("comment");
  }

  static boolean viewer(String origin, int width, int height, int rootWidth, int rootHeight) {
    if (preview(origin) || rootWidth <= 0 || rootHeight <= 0
        || width < rootWidth * .75 || height < rootHeight * .20) return false;
    String s = origin == null ? "" : origin.toLowerCase(Locale.ROOT);
    // Landscape video may be letterboxed in a portrait viewer. Unlabelled
    // feed surfaces need stronger evidence than a wide, short autoplay card.
    return s.contains("viewer") || s.contains("fullscreen") || s.contains("full_screen")
        || height >= rootHeight * .65;
  }

  static boolean feedPage(String origin, int pageHeight, int pagerHeight, int rootHeight,
      int pagerWidth, int rootWidth) {
    if (preview(origin) || rootWidth <= 0 || rootHeight <= 0
        || pagerWidth < .85 * rootWidth || pagerHeight < .70 * rootHeight
        || pageHeight < .90 * pagerHeight || pageHeight > 1.10 * pagerHeight) return false;
    String s = origin == null ? "" : origin.toLowerCase(Locale.ROOT);
    return s.contains("viewer") || s.contains("fullscreen") || s.contains("full_screen")
        || s.contains("feed") || s.equals("video_channel") || s.equals("video_chaining");
  }

  // A Feed viewer may reserve space for its header. Use the adjacent
  // page's actual center when attached, otherwise use one item stride.
  static int pageDelta(int direction, int viewport, int top, int height, int adjacentCenter) {
    int delta = adjacentCenter - viewport / 2;
    if (direction * delta >= viewport * .65 && direction * delta <= viewport * 1.35)
      return delta;
    return top + height / 2 - viewport / 2 + direction * height;
  }

  /** One initial play plus one bounded retry per centered binding. */
  static final class Requests {
    private Object player;
    private String media;
    private int attempts;
    private long last;

    void clear() {
      player = null;
      media = null;
      attempts = 0;
      last = 0;
    }

    boolean take(Object target, String id, long now) {
      if (target == null || id == null) return false;
      if (target != player || !Objects.equals(media, id)) {
        player = target;
        media = id;
        attempts = 0;
      }
      if (attempts >= 2 || (attempts > 0 && now - last < 700)) return false;
      last = now;
      attempts++;
      return true;
    }
  }
}
