package ir.kuchik.app

import ir.kuchik.core.data.extension
import ir.kuchik.core.data.store.NamingContext
import ir.kuchik.core.data.store.NamingPattern
import ir.kuchik.core.model.AudioMode
import ir.kuchik.core.model.ImageInfo
import ir.kuchik.core.model.ImagePlan
import ir.kuchik.core.model.ImgFormat
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.PresetId
import ir.kuchik.core.model.Presets
import ir.kuchik.core.model.QualityTier
import ir.kuchik.core.model.VidCodec
import ir.kuchik.core.model.VideoInfo
import ir.kuchik.core.model.VideoPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The numbers the whole product rests on. These are pure functions, so they are
 * cheap to pin: every "the app promised X and produced Y" bug in the audit came
 * from a hard-coded number that nobody could test.
 */
class PlanTest {

    private fun video(
        width: Int = 1920,
        height: Int = 1080,
        bitrate: Int = 8_000_000,
        fps: Float = 30f,
        bytes: Long = 20_000_000L,
        durationMs: Long = 20_000L,
    ) = VideoInfo(
        width = width,
        height = height,
        mime = "video/avc",
        bitrate = bitrate,
        fps = fps,
        durationMs = durationMs,
        rotation = 0,
        isHdr = false,
        audioTracks = 1,
        bytes = bytes,
    )

    private fun image(width: Int = 4000, height: Int = 3000, bytes: Long = 3_000_000L) =
        ImageInfo(width, height, "image/jpeg", bytes, 0, false)

    // ---------------------------------------------------------------- dimensions

    @Test
    fun `short side never upscales a small clip`() {
        val small = video(width = 640, height = 480)
        assertEquals(480, VideoPlan.shortSide(small, 1080))
        assertFalse(VideoPlan.isDownscale(small, 1080))
    }

    @Test
    fun `short side honours the request when it really shrinks`() {
        val big = video(width = 3840, height = 2160)
        assertEquals(720, VideoPlan.shortSide(big, 720))
        assertTrue(VideoPlan.isDownscale(big, 720))
    }

    @Test
    fun `portrait keeps its shape`() {
        val portrait = video(width = 1080, height = 1920)
        assertEquals(1080, portrait.shortSide)
        val target = 720
        assertEquals(720, VideoPlan.widthFor(portrait, target))
        assertEquals(1280, VideoPlan.heightFor(portrait, target))
    }

    @Test
    fun `landscape shape is preserved`() {
        val landscape = video(width = 1920, height = 1080)
        assertEquals(1280, VideoPlan.widthFor(landscape, 720))
        assertEquals(720, VideoPlan.heightFor(landscape, 720))
    }

    @Test
    fun `fps never exceeds the source`() {
        val slow = video(fps = 24f)
        assertEquals(24, VideoPlan.fps(slow, 30))
        val fast = video(fps = 60f)
        assertEquals(30, VideoPlan.fps(fast, 30))
    }

    // ------------------------------------------------------------------- bitrate

    @Test
    fun `derived bitrate of a 1080p balanced clip is realistic`() {
        val info = video()
        val kbps = VideoPlan.kbps(info, Presets.video(PresetId.BALANCED), AudioMode.AAC_96.encoderKbps, 20.0)
        assertTrue("was $kbps", kbps in 1_500..4_500)
    }

    @Test
    fun `a low bitrate source is never inflated`() {
        // 1.2 Mbit/s source must not be re-encoded at 3 Mbit/s.
        val info = video(bitrate = 1_200_000)
        val kbps = VideoPlan.kbps(info, Presets.video(PresetId.HIGH), AudioMode.KEEP.encoderKbps, 20.0)
        assertTrue("was $kbps", kbps <= 1_200)
    }

    @Test
    fun `byte budget is converted to a bitrate that fits it`() {
        val info = video(durationMs = 10_000L)
        val params = Params.Video(videoKbps = null, targetBytes = 5_000_000L, audio = AudioMode.REMOVE)
        val kbps = VideoPlan.kbps(info, params, 0, 10.0)
        val bytes = kbps * 1000.0 / 8.0 * 10.0
        assertTrue("budget overshoot: $bytes", bytes <= 5_000_000)
    }

    @Test
    fun `floor is respected for tiny targets`() {
        val info = video(durationMs = 60_000L)
        val params = Params.Video(targetBytes = 1_000L, audio = AudioMode.REMOVE)
        assertTrue(VideoPlan.kbps(info, params, 0, 60.0) >= VideoPlan.MIN_KBPS)
    }

    @Test
    fun `hevc needs fewer bits than h264 for the same picture`() {
        val info = video()
        val h264 = VideoPlan.autoKbps(info, 1080, 30, VidCodec.H264, QualityTier.BALANCED)
        val hevc = VideoPlan.autoKbps(info, 1080, 30, VidCodec.HEVC, QualityTier.BALANCED)
        assertTrue(hevc < h264)
    }

    // -------------------------------------------------------------------- presets

    @Test
    fun `no preset upscales a 480p clip`() {
        val small = video(width = 640, height = 480, bitrate = 900_000)
        Presets.all.forEach { id ->
            val params = Presets.video(id)
            assertEquals(
                "$id must not upscale",
                480,
                VideoPlan.shortSide(small, params.height),
            )
        }
    }

    @Test
    fun `image defaults are a compatible format`() {
        assertEquals(ImgFormat.JPEG, Presets.image(PresetId.BALANCED).format)
    }

    @Test
    fun `a byte budget above the source is clamped to the source`() {
        val info = image(bytes = 1_000_000L)
        val target = ImagePlan.targetFor(info, 10_000_000L)
        assertTrue("was $target", target != null && target in 960_000..1_000_000L)
    }

    @Test
    fun `quality can never fall below the floor`() {
        assertEquals(ImagePlan.QUALITY_FLOOR, ImagePlan.clampQuality(1))
        assertEquals(100, ImagePlan.clampQuality(140))
    }

    @Test
    fun `a bigger result means keeping the original`() {
        assertTrue(ImagePlan.shouldKeepOriginal(before = 1_000_000, after = 990_000, forced = false))
        assertFalse(ImagePlan.shouldKeepOriginal(before = 1_000_000, after = 400_000, forced = false))
        // An explicit crop/rotation is a request we must honour even if it grows.
        assertFalse(ImagePlan.shouldKeepOriginal(before = 1_000_000, after = 1_100_000, forced = true))
    }

    @Test
    fun `already small videos are left alone`() {
        val tiny = video(width = 1280, height = 720, bitrate = 700_000, bytes = 900_000)
        assertTrue(VideoPlan.alreadySmall(tiny, Presets.video(PresetId.BALANCED)))
        val big = video(bytes = 40_000_000L)
        assertFalse(VideoPlan.alreadySmall(big, Presets.video(PresetId.BALANCED)))
    }

    // ------------------------------------------------------------------ file name

    @Test
    fun `file name uses the format that was really encoded`() {
        val context = NamingContext(originalName = "IMG_1234", index = 0, preset = "balanced")
        val name = NamingPattern.format(NamingPattern.DEFAULT, context, ImgFormat.JPEG.extension)
        assertTrue(name, name.endsWith(".jpg"))
        assertFalse(name, name.endsWith(".heic"))
    }

    @Test
    fun `file name never keeps a wrong extension`() {
        val context = NamingContext(originalName = "photo.png", index = 0, preset = "balanced")
        val name = NamingPattern.format(NamingPattern.DEFAULT, context, "jpg")
        assertTrue(name, name.endsWith(".jpg"))
        assertFalse(name, name.endsWith(".png"))
    }
}
