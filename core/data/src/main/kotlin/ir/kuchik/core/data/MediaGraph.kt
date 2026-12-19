package ir.kuchik.core.data

import android.content.Context
import androidx.work.WorkManager
import ir.kuchik.core.data.db.KuchikDatabase
import ir.kuchik.core.data.store.AlbumQuery
import ir.kuchik.core.data.store.MediaStoreSaver
import ir.kuchik.core.media.AudioExtractor
import ir.kuchik.core.media.GifMaker
import ir.kuchik.core.media.ImageEngine
import ir.kuchik.core.media.ImageEngineImpl
import ir.kuchik.core.media.ThermalMonitor
import ir.kuchik.core.media.VideoEngine
import ir.kuchik.core.media.PdfExporter
import ir.kuchik.core.media.TimelineFrames
import ir.kuchik.core.media.VideoEngineImpl
import ir.kuchik.core.media.VideoProbe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object MediaGraph {

    @Volatile
    private var ready = false

    lateinit var jobs: JobRepository
        private set

    lateinit var images: ImageEngine
        private set

    lateinit var videos: VideoEngine
        private set

    lateinit var notifications: ExportNotifications
        private set

    lateinit var thermal: ThermalMonitor
        private set

    lateinit var saver: MediaStoreSaver
        private set

    lateinit var albums: AlbumQuery
        private set

    lateinit var queue: JobQueue
        private set

    lateinit var settings: SettingsStore
        private set

    lateinit var presets: PresetRepository
        private set

    lateinit var watch: WatchScheduler
        private set

    lateinit var timeline: TimelineFrames
        private set

    lateinit var audio: AudioExtractor
        private set

    lateinit var gif: GifMaker
        private set

    lateinit var pdf: PdfExporter
        private set

    private lateinit var scope: CoroutineScope

    fun ensure(context: Context) {
        if (ready) return
        synchronized(this) {
            if (ready) return
            val app = context.applicationContext
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val database = KuchikDatabase.create(app)
            settings = SettingsStore(app)
            jobs = JobRepository(database.jobs())
            images = ImageEngineImpl(app)
            videos = VideoEngineImpl(app)
            notifications = ExportNotifications(app)
            thermal = ThermalMonitor(app)
            saver = MediaStoreSaver(app)
            albums = AlbumQuery(app)
            presets = PresetRepository(database.presets())
            watch = WatchScheduler(app)
            timeline = TimelineFrames(app)
            audio = AudioExtractor(app)
            gif = GifMaker(VideoProbe(app), timeline)
            pdf = PdfExporter(app, images)
            queue = JobQueue(
                context = app,
                repo = jobs,
                images = images,
                saver = saver,
                thermal = thermal,
                workManager = WorkManager.getInstance(app),
                scope = scope,
            )
            queue.start()
            scope.launch {
                if (settings.settings.first().watchEnabled) watch.enable()
            }
            scope.launch { Maintenance.tidy(app, jobs) }
            ready = true
        }
    }
}
