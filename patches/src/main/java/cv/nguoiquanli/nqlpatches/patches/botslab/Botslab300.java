// SPDX-License-Identifier: GPL-3.0-only
package cv.nguoiquanli.nqlpatches.patches.botslab;

import java.io.*;
import java.security.*;
import java.util.Map;

/** Verified ARM64 snapshot only. Data references require the original Dart object numbering. */
public final class Botslab300 {
    private Botslab300() {}
    private static final String SHA256 = "c6a8585581bca3748348654a24eafa230df0188695ad5078792ee2cc5fbd2524";

    public static boolean matches(File file) throws IOException {
        if (file.length()!=82052000L) return false;
        try (InputStream in=new FileInputStream(file)) {
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            byte[] block=new byte[131072];
            for (int n;(n=in.read(block))!=-1;) digest.update(block,0,n);
            StringBuilder hex=new StringBuilder();
            for (byte value:digest.digest()) hex.append(Integer.toHexString(256+(value&255)).substring(1));
            return SHA256.contentEquals(hex);
        } catch (NoSuchAlgorithmException unavailable) { throw new IOException(unavailable); }
    }

    public static void extend(Map<String,String> plan) {

        // CameraControllerTabBarExtraWidget getters and the positioned live ad.
        // Use the existing empty SizedBox and keep both recording controls.
        plan.put("LIVE_OFFER",
                "425dd10 a9bf79fd f9633760\n" +
                "425dd14 aa0f03fd d65f03c0\n" +
                "446cce4 91420f60 f9633760\n" +
                "446cce8 f9476400 d503201f\n" +
                "4c00670 9142d360 f9633760\n" +
                "4c00674 f940e400 d503201f\n");

        // Take the existing no-strip branches before constructing the fixed-height
        // wrapper for portrait, secondary, ecology and AI camera layouts. Do not
        // remove any pages or change the controller index.
        plan.put("CAMERA_TABS",
                "42b7824 37200140 1400000a\n" +
                "44d5140 37200160 1400000b\n" +
                "44d6114 37200300 14000018\n" +
                "44d72c0 37200160 1400000b\n");

        // Remove the divided camera and doorbell subscription rows, dedicated
        // service headings, activation rows and revamp header chips. Skip the inline
        // deviceCloudRecord builder without disabling playback or its settings.
        plan.put("DEVICE_OFFERS",
                "4413a2c a9bf79fd f9633760\n" +
                "4413a30 aa0f03fd d65f03c0\n" +
                "4413c4c a9bf79fd f9633760\n" +
                "4413c50 aa0f03fd d65f03c0\n" +
                "4420a4c 37200dc0 1400006e\n" +
                "4423684 a9bf79fd f9633760\n" +
                "4423688 aa0f03fd d65f03c0\n" +
                "44236e4 a9bf79fd f9633760\n" +
                "44236e8 aa0f03fd d65f03c0\n" +
                "442c540 372001e2 1400000f\n" +
                "4436574 37200401 14000020\n" +
                "44877a0 a9bf79fd f9633760\n" +
                "44877a4 aa0f03fd d65f03c0\n" +
                "4491100 a9bf79fd f9633760\n" +
                "4491104 aa0f03fd d65f03c0\n" +
                "457ab58 a9bf79fd f9633760\n" +
                "457ab5c aa0f03fd d65f03c0\n" +
                "457e9c4 a9bf79fd f9633760\n" +
                "457e9c8 aa0f03fd d65f03c0\n" +
                "4580f0c a9bf79fd f9633760\n" +
                "4580f10 aa0f03fd d65f03c0\n" +
                "4580f64 a9bf79fd f9633760\n" +
                "4580f68 aa0f03fd d65f03c0\n" +
                "46a3ec4 a9bf79fd f9633760\n" +
                "46a3ec8 aa0f03fd d65f03c0\n" +
                "46a3f28 a9bf79fd f9633760\n" +
                "46a3f2c aa0f03fd d65f03c0\n" +
                "4b6e5d0 a9bf79fd f9633760\n" +
                "4b6e5d4 aa0f03fd d65f03c0\n");

        // Skip operation and ad settings in both lists. Use a null default marker
        // only for ops.promotion and ops.recommend_ad. The two leaf paths in the
        // omitted operations row force the cached callback off and select false
        // after sync. Already opted-out users skip the setter. All other callers
        // of the shared preference helper retain the original read and write paths.
        // Also disable the local businessAdPromotion flag.
        plan.put("MARKETING",
                "22babc0 a9bf79fd 9100c2c0\n" +
                "22babc4 aa0f03fd d65f03c0\n" +
                "36e67ac 910082c1 aa1603e1\n" +
                "36e6974 6b16005f 14141ac4\n" +
                "36e69b8 f81d03a0 14141aa9\n" +
                "3bbbbd0 372007c1 1400003e\n" +
                "3bc7adc 37200904 14000048\n" +
                "3bc7f8c 37200904 14000048\n" +
                "3bed458 372008e1 14000047\n" +
                "3bed45c f85e83a2 f81d03a0\n" +
                "3bed460 f85c83a0 f85f03a5\n" +
                "3bed464 b8413041 6b1600bf\n" +
                "3bed468 8b1c8021 54000040\n" +
                "3bed46c 979bc64c 17ebe554\n" +
                "3bed470 b840b002 9100c2c5\n" +
                "3bed474 8b1c8042 6b05001f\n" +
                "3bed478 91437f61 54000040\n" +
                "3bed47c f9470021 f81d03b6\n" +
                "3bed480 91437f63 17ebe554\n" +
                "3bed484 f9470463 f85f03a5\n" +
                "3bed488 aa1603e5 6b1600bf\n" +
                "3bed48c 978cc544 54000041\n" +
                "3bed490 f81c03a0 9100c2c2\n" +
                "3bed494 978b550e 6b16005f\n" +
                "3bed498 aa0003e1 17ebe538\n" +
                "3f5fa18 910082c1 aa1603e1\n");

        // Reuse the two debug callbacks as platform messages. Their skipped prefixes
        // contain leaf loops for the classic and current list. Shift compressed references
        // backwards inside the same array with no allocation, then use the original
        // store and write barrier for the new first item before the General group.
        // Two debug-only Text records share the same 38 bytes after adding an inherited
        // bold TextStyle. Both localized titles use fixed-width UTF-16 debug captions.
        plan.put("SETTINGS",
                "17e664 0044005b 00f90054\n" +
                "17e668 00620065 00200079\n" +
                "17e66c 00670075 00680063\n" +
                "17e670 0020005d 006e1ec9\n" +
                "17e674 5f624eba 00200068\n" +
                "17e678 8e2a8ddf 1ea30062\n" +
                "17e67c 6846753b 0020006e\n" +
                "17e680 517376f8 00e10076\n" +
                "1a7eac 005b9d65 00509d65\n" +
                "1a7eb0 00650044 00740061\n" +
                "1a7eb4 00750062 00680063\n" +
                "1a7eb8 005d0067 00730020\n" +
                "1a7ebc 6d4b0020 00740065\n" +
                "1a7ec0 6a218bd5 00690074\n" +
                "1a7ec4 5f005f0f 0067006e\n" +
                "1a7ec8 41ac5173 41ac0073\n" +
                "12e153c 34128181 af5f8181\n" +
                "12e1540 818181e6 b90d2b81\n" +
                "12e1550 ea2a0181 cf618181\n" +
                "3bc84e0 37200700 d503201f\n" +
                "3bc8598 8b020839 14000765\n" +
                "3bca328 f85f03a0 1400000b\n" +
                "3bca32c b840f003 8b020839\n" +
                "3bca330 8b1c8063 91003f39\n" +
                "3bca334 f81e83a3 91003c30\n" +
                "3bca338 91487b61 eb10033f\n" +
                "3bca33c f9443821 540000a0\n" +
                "3bca340 aa1603e2 b85fc331\n" +
                "3bca344 94498654 b9000331\n" +
                "3bca348 f9405f61 d1001339\n" +
                "3bca34c f81f03a0 17fffffb\n" +
                "3bca350 978f5a68 17fff894\n" +
                "3bca354 aa0003e3 d503201f\n" +
                "3bca358 f85f03a0 d503201f\n" +
                "3bca35c f81e03a3 d503201f\n" +
                "3bca360 b809f060 d503201f\n" +
                "3bca364 910082c0 d503201f\n" +
                "3bca368 b80a7060 d503201f\n" +
                "3bca36c 9100c2c1 d503201f\n" +
                "3bca370 b808f061 d503201f\n" +
                "3bca374 b8093060 d503201f\n" +
                "3bca378 b8097061 d503201f\n" +
                "3bca37c aa0303e1 d503201f\n" +
                "3bca380 aa1603e2 d503201f\n" +
                "3bca384 f945e764 f81e83b6\n" +
                "3bca388 978b9ed6 f9405f70\n" +
                "3bca38c f9405f70 f9428b7e\n" +
                "3bca390 f85e83be a90141fe\n" +
                "3bca394 a900c1fe 91437f70\n" +
                "3bca398 f85e03b0 f9475e10\n" +
                "3bca39c f90001f0 a90041f6\n" +
                "3bca3a0 f9402f64 f9429364\n" +
                "3bca3a4 9798fc6a 944677d6\n" +
                "3bca40c f85f03a0 1400000b\n" +
                "3bca410 b8413003 8b020839\n" +
                "3bca414 8b1c8063 91003f39\n" +
                "3bca418 f81e83a3 91003c30\n" +
                "3bca41c 91437f61 eb10033f\n" +
                "3bca420 f9476021 540000a0\n" +
                "3bca424 aa1603e2 b85fc331\n" +
                "3bca428 9449861b b9000331\n" +
                "3bca42c f9405f61 d1001339\n" +
                "3bca430 f81f03a0 17fffffb\n" +
                "3bca434 978f5a2f 1400907c\n" +
                "3bca438 aa0003e3 d503201f\n" +
                "3bca43c f85f03a0 d503201f\n" +
                "3bca440 f81e03a3 d503201f\n" +
                "3bca444 b809f060 d503201f\n" +
                "3bca448 910082c0 d503201f\n" +
                "3bca44c b80a7060 d503201f\n" +
                "3bca450 9100c2c1 d503201f\n" +
                "3bca454 b808f061 d503201f\n" +
                "3bca458 b8093060 d503201f\n" +
                "3bca45c b8097061 d503201f\n" +
                "3bca460 aa0303e1 d503201f\n" +
                "3bca464 aa1603e2 d503201f\n" +
                "3bca468 f945e764 f81e83b6\n" +
                "3bca46c 978b9e9d f9405f70\n" +
                "3bca470 f9405f70 f9428b7e\n" +
                "3bca474 f85e83be a90141fe\n" +
                "3bca478 a900c1fe 91437f70\n" +
                "3bca47c f85e03b0 f9475e10\n" +
                "3bca480 f90001f0 a90041f6\n" +
                "3bca484 f9402f64 f9429364\n" +
                "3bca488 9798fc31 9446779d\n" +
                "3bee584 54000621 d503201f\n" +
                "3bee61c 8b020839 17ff6f7d\n");

        // Switch only the Text data reference, after applying SETTINGS.
        plan.put("VI",
                "12e153c af5f8181 d03e8181\n");

        // Three IotThemeOptions2 palettes and six CameraTheme palettes. Redirect
        // semantic color references and the foreground of their shared TextStyles,
        // then select dark Material brightness, theme provider and launch surface.
        // The two themes are alternatives applied to a private copy at startup.
        plan.put("BLACK",
                "12ccc94 442b9b45 432b9b45\n" +
                "12ccc98 ef432b8e e5472b95\n" +
                "12ccc9c 2bee452b 2bba432b\n" +
                "12ccca0 452b9b45 432b9b45\n" +
                "12ccca4 fc432bed ef432bc2\n" +
                "12ccca8 2bf5432b 2bbf432b\n" +
                "12cccac 442bfb43 432b8d44\n" +
                "12cccb0 bf482b8d e5472bfb\n" +
                "12ccce8 432b8e44 472b9543\n" +
                "12cccec ee452bef ba432be5\n" +
                "12cccf4 432bed45 432bc243\n" +
                "12cccf8 f5432bfc bf432bef\n" +
                "12cccfc 2bfb432b 2b8d442b\n" +
                "12ccd00 442b8d44 472bfb43\n" +
                "12ccd04 ef432b8e ef432be5\n" +
                "12ccd38 2b8e442b 2b95432b\n" +
                "12ccd3c 452bef43 432be547\n" +
                "12ccd40 9b452bee 9b452bba\n" +
                "12ccd44 2bed452b 2bc2432b\n" +
                "12ccd48 432bfc43 432bef43\n" +
                "12ccd4c fb432bf5 8d442bbf\n" +
                "12ccd50 2b8d442b 2bfb432b\n" +
                "12ccd54 432b8e44 432be547\n" +
                "12ccd8c eb452b95 e5472b95\n" +
                "12ccd90 2bea452b 2bba432b\n" +
                "12ccd9c 2bf5432b 2bbf432b\n" +
                "12ccda0 442bea45 432b8d44\n" +
                "12ccda4 b8432b8d e5472bfb\n" +
                "12ccdd4 8e442b9b 95432b9b\n" +
                "12ccdd8 2bef432b 2be5472b\n" +
                "12ccddc 452bee45 452bba43\n" +
                "12ccde0 ed452b9b c2432b9b\n" +
                "12ccde4 2bfc432b 2bef432b\n" +
                "12ccde8 432bf543 442bbf43\n" +
                "12ccdec 8d442bfb fb432b8d\n" +
                "12ccdf0 2b8e442b 2be5472b\n" +
                "12cce20 2beb452b 2b95432b\n" +
                "12cce24 452b9543 432be547\n" +
                "12cce28 e9452bea e9452bba\n" +
                "12cce30 452bef43 432bef43\n" +
                "12cce34 ea452bf0 8d442bbf\n" +
                "12cce38 2b8d442b 2bfb432b\n" +
                "12cce3c 432bb843 432be547\n" +
                "12cce6c 432b8e44 472b9543\n" +
                "12cce70 ee452bef ba432be5\n" +
                "12cce7c f5432bfc bf432bef\n" +
                "12cce80 2bfb432b 2b8d442b\n" +
                "12cce84 432b8d44 472bfb43\n" +
                "12cce88 95432bef 95432be5\n" +
                "12cceb4 492b9b45 432b9b45\n" +
                "12cceb8 9d492b9d e5472b95\n" +
                "12ccebc 2bea452b 2bba432b\n" +
                "12ccec8 2bf5432b 2bbf432b\n" +
                "12ccecc 442bea45 432b8d44\n" +
                "12cced0 b8432b8d e5472bfb\n" +
                "12ccf00 9d492b9b 95432b9b\n" +
                "12ccf04 2b9d492b 2be5472b\n" +
                "12ccf08 452bea45 452bba43\n" +
                "12ccf14 452bfb43 442bbf43\n" +
                "12ccf18 8d442bea fb432b8d\n" +
                "12ccf1c 2bb8432b 2be5472b\n" +
                "12da9a8 818181f5 818181bf\n" +
                "12daa00 432b8a81 442b8a81\n" +
                "12daa04 818181fb 8181818d\n" +
                "12daa40 81fc432b 81c2432b\n" +
                "12dac50 818181fc 818181c2\n" +
                "12dadd8 81fb432b 818d442b\n" +
                "12dae38 818181fc 818181c2\n" +
                "12dafec 81fb432b 818d442b\n" +
                "12db02c 81fc432b 81c2432b\n" +
                "3d65968 f9418210 f9429e10\n" +
                "495cb9c f9415021 f9414c21\n" +
                "495e5e4 91415b60 91406360\n" +
                "495e5e8 f943f000 f9412800\n");

        // Same semantic slots as BLACK, with distinct charcoal background and cards.
        plan.put("GRAY",
                "12ccc98 ef432b8e a4442bc6\n" +
                "12ccc9c 2bee452b 2bba432b\n" +
                "12ccca0 452b9b45 432b9b45\n" +
                "12ccca4 fc432bed ef432bc2\n" +
                "12ccca8 2bf5432b 2bbf432b\n" +
                "12cccac 442bfb43 432b8d44\n" +
                "12cccb0 bf482b8d a4442bfb\n" +
                "12ccce8 432b8e44 442bc644\n" +
                "12cccec ee452bef ba432ba4\n" +
                "12cccf4 432bed45 432bc243\n" +
                "12cccf8 f5432bfc bf432bef\n" +
                "12cccfc 2bfb432b 2b8d442b\n" +
                "12ccd00 442b8d44 442bfb43\n" +
                "12ccd04 ef432b8e ef432ba4\n" +
                "12ccd38 2b8e442b 2bc6442b\n" +
                "12ccd3c 452bef43 432ba444\n" +
                "12ccd40 9b452bee 9b452bba\n" +
                "12ccd44 2bed452b 2bc2432b\n" +
                "12ccd48 432bfc43 432bef43\n" +
                "12ccd4c fb432bf5 8d442bbf\n" +
                "12ccd50 2b8d442b 2bfb432b\n" +
                "12ccd54 432b8e44 432ba444\n" +
                "12ccd88 432b9b45 442b9b45\n" +
                "12ccd8c eb452b95 a4442bc6\n" +
                "12ccd90 2bea452b 2bba432b\n" +
                "12ccd9c 2bf5432b 2bbf432b\n" +
                "12ccda0 442bea45 432b8d44\n" +
                "12ccda4 b8432b8d a4442bfb\n" +
                "12ccdd4 8e442b9b c6442b9b\n" +
                "12ccdd8 2bef432b 2ba4442b\n" +
                "12ccddc 452bee45 452bba43\n" +
                "12ccde0 ed452b9b c2432b9b\n" +
                "12ccde4 2bfc432b 2bef432b\n" +
                "12ccde8 432bf543 442bbf43\n" +
                "12ccdec 8d442bfb fb432b8d\n" +
                "12ccdf0 2b8e442b 2ba4442b\n" +
                "12cce20 2beb452b 2bc6442b\n" +
                "12cce24 452b9543 432ba444\n" +
                "12cce28 e9452bea e9452bba\n" +
                "12cce30 452bef43 432bef43\n" +
                "12cce34 ea452bf0 8d442bbf\n" +
                "12cce38 2b8d442b 2bfb432b\n" +
                "12cce3c 432bb843 432ba444\n" +
                "12cce6c 432b8e44 442bc644\n" +
                "12cce70 ee452bef ba432ba4\n" +
                "12cce7c f5432bfc bf432bef\n" +
                "12cce80 2bfb432b 2b8d442b\n" +
                "12cce84 432b8d44 442bfb43\n" +
                "12cce88 95432bef 95432ba4\n" +
                "12cceb4 492b9b45 442b9b45\n" +
                "12cceb8 9d492b9d a4442bc6\n" +
                "12ccebc 2bea452b 2bba432b\n" +
                "12ccec8 2bf5432b 2bbf432b\n" +
                "12ccecc 442bea45 432b8d44\n" +
                "12cced0 b8432b8d a4442bfb\n" +
                "12ccf00 9d492b9b c6442b9b\n" +
                "12ccf04 2b9d492b 2ba4442b\n" +
                "12ccf08 452bea45 452bba43\n" +
                "12ccf14 452bfb43 442bbf43\n" +
                "12ccf18 8d442bea fb432b8d\n" +
                "12ccf1c 2bb8432b 2ba4442b\n" +
                "12da9a8 818181f5 818181bf\n" +
                "12daa00 432b8a81 442b8a81\n" +
                "12daa04 818181fb 8181818d\n" +
                "12daa40 81fc432b 81c2432b\n" +
                "12dac50 818181fc 818181c2\n" +
                "12dadd8 81fb432b 818d442b\n" +
                "12dae38 818181fc 818181c2\n" +
                "12dafec 81fb432b 818d442b\n" +
                "12db02c 81fc432b 81c2432b\n" +
                "3d65968 f9418210 f9429e10\n" +
                "495cb9c f9415021 f9414c21\n" +
                "495e5e4 91415b60 91483760\n" +
                "495e5e8 f943f000 f945e400\n");
    }
}
