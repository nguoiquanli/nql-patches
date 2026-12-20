// SPDX-License-Identifier: GPL-3.0-only
package cv.nguoiquanli.fbbg;

public final class FacebookPlaybackPolicyTest {
  static void check(boolean value) {
    if (!value) throw new AssertionError();
  }

  public static void main(String[] args) {
    for (String s : new String[]{"FB_SHORTS_FEED_UNIT", "fb_shorts_in_feed_unit_visible",
        "story_tray", "stories_preview", "fb_shorts_viewer_comment_sheet", "inline_preview"})
      check(!PlaybackPolicy.viewer(s, 1080, 2200, 1080, 2400));
    check(!PlaybackPolicy.viewer(null, 350, 600, 1080, 2400));
    check(!PlaybackPolicy.viewer("feed", 1080, 640, 1080, 2400));
    check(PlaybackPolicy.viewer("fb_shorts_viewer", 1080, 2100, 1080, 2400));
    check(PlaybackPolicy.viewer("video_fullscreen", 1080, 608, 1080, 2400));
    check(PlaybackPolicy.viewer(null, 1080, 2200, 1080, 2400));

    for (String s : new String[]{"feed_video", "newsfeed_video", "video_viewer", "video_chaining"})
      check(PlaybackPolicy.feedPage(s, 1980, 2100, 2400, 1080, 1080));
    check(!PlaybackPolicy.feedPage("fb_shorts_feed_unit", 2100, 2100, 2400, 1080, 1080));
    check(!PlaybackPolicy.feedPage("feed_video", 640, 2100, 2400, 1080, 1080));
    check(!PlaybackPolicy.feedPage("feed_video", 640, 640, 2400, 1080, 1080));
    check(PlaybackPolicy.pageDelta(1, 2100, 60, 1980, 3050) == 2000);
    check(PlaybackPolicy.pageDelta(-1, 2100, 60, 1980, -950) == -2000);
    check(PlaybackPolicy.pageDelta(1, 2100, 60, 1980, 1050) == 1980);
    check(PlaybackPolicy.pageDelta(-1, 2100, 60, 1980, 1050) == -1980);

    PlaybackPolicy.Requests requests = new PlaybackPolicy.Requests();
    Object first = new Object(), replacement = new Object();
    check(requests.take(first, "B", 200));
    check(!requests.take(first, "B", 280));
    check(requests.take(replacement, "B", 360));
    check(!requests.take(replacement, "B", 880));
    check(requests.take(replacement, "B", 1060));
    check(!requests.take(replacement, "B", 2200));
    check(requests.take(replacement, "C", 2280));
    requests.clear();
    check(requests.take(replacement, "C", 2350));
    System.out.println("Viewer admission, player replacement, retry and reset passed");
  }
}
