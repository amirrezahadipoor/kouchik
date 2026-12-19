package ir.kuchik.app.di

import android.content.Context
import ir.kuchik.core.data.JobQueue
import ir.kuchik.core.data.JobRepository
import ir.kuchik.core.data.MediaGraph
import ir.kuchik.core.data.SettingsStore
import ir.kuchik.core.data.store.AlbumQuery
import ir.kuchik.core.data.store.MediaStoreSaver
import ir.kuchik.core.media.ImageEngine
import ir.kuchik.core.media.VideoEngine

class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    private val core: Unit by lazy(LazyThreadSafetyMode.NONE) { MediaGraph.ensure(appContext) }

    val settings: SettingsStore by lazy(LazyThreadSafetyMode.NONE) { core.let { MediaGraph.settings } }

    val jobs: JobRepository by lazy(LazyThreadSafetyMode.NONE) { core.let { MediaGraph.jobs } }

    val images: ImageEngine by lazy(LazyThreadSafetyMode.NONE) { core.let { MediaGraph.images } }

    val videos: VideoEngine by lazy(LazyThreadSafetyMode.NONE) { core.let { MediaGraph.videos } }

    val saver: MediaStoreSaver by lazy(LazyThreadSafetyMode.NONE) { core.let { MediaGraph.saver } }

    val albums: AlbumQuery by lazy(LazyThreadSafetyMode.NONE) { core.let { MediaGraph.albums } }

    val queue: JobQueue by lazy(LazyThreadSafetyMode.NONE) { core.let { MediaGraph.queue } }
}
