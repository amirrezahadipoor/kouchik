package ir.kuchik.core.media

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import ir.kuchik.core.model.ExifPolicy
import ir.kuchik.core.model.ImgFormat
import java.io.File

class ExifSupport(private val context: Context) {

    fun orientation(uri: Uri): Int = loaded(uri)
        ?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        ?: ExifInterface.ORIENTATION_NORMAL

    fun hasGps(uri: Uri): Boolean = loaded(uri)?.latLong != null

    /**
     * Copies the tags the user asked for onto the freshly encoded file.
     *
     * Never throws: ExifInterface rejects some containers (HEIC on some ROMs,
     * WebP on old devices) and a metadata failure must never cost the user the
     * whole compression (P0-13). PNG carries no EXIF at all, so it is skipped.
     */
    fun applyPolicy(source: Uri, target: File, policy: ExifPolicy, format: ImgFormat? = null) {
        if (format == ImgFormat.PNG) return
        runCatching {
            if (policy == ExifPolicy.STRIP_ALL) {
                ExifInterface(target.absolutePath).apply {
                    setAttribute(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL.toString(),
                    )
                    saveAttributes()
                }
                return
            }
            val src = loaded(source) ?: return
            val dst = ExifInterface(target.absolutePath)
            keepTags.forEach { tag ->
                src.getAttribute(tag)?.let { copyTag(dst, tag, it) }
            }
            if (policy == ExifPolicy.KEEP_ALL) {
                gpsTags.forEach { tag ->
                    src.getAttribute(tag)?.let { copyTag(dst, tag, it) }
                }
            }
            dst.setAttribute(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL.toString(),
            )
            dst.saveAttributes()
        }
    }

    /** One bad tag (a value the target container rejects) must not drop the others. */
    private fun copyTag(dst: ExifInterface, tag: String, value: String) {
        runCatching { dst.setAttribute(tag, value) }
    }

    private fun loaded(uri: Uri): ExifInterface? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
    }.getOrNull()

    private companion object {
        val keepTags = listOf(
            ExifInterface.TAG_MAKE,
            ExifInterface.TAG_MODEL,
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_DATETIME,
            ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
            ExifInterface.TAG_EXPOSURE_TIME,
            ExifInterface.TAG_F_NUMBER,
            ExifInterface.TAG_ISO_SPEED_RATINGS,
            ExifInterface.TAG_FOCAL_LENGTH,
            ExifInterface.TAG_FLASH,
            ExifInterface.TAG_WHITE_BALANCE,
            ExifInterface.TAG_METERING_MODE,
            ExifInterface.TAG_SCENE_CAPTURE_TYPE,
            ExifInterface.TAG_SUBJECT_DISTANCE,
            ExifInterface.TAG_LENS_MODEL,
            ExifInterface.TAG_COLOR_SPACE,
            ExifInterface.TAG_IMAGE_DESCRIPTION,
            ExifInterface.TAG_ARTIST,
            ExifInterface.TAG_COPYRIGHT,
        )

        val gpsTags = listOf(
            ExifInterface.TAG_GPS_LATITUDE,
            ExifInterface.TAG_GPS_LATITUDE_REF,
            ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE,
            ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_GPS_TIMESTAMP,
            ExifInterface.TAG_GPS_DATESTAMP,
            ExifInterface.TAG_GPS_PROCESSING_METHOD,
        )
    }
}
