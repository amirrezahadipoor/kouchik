package ir.kuchik.core.media

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi

object MediaPool {

    private val cores: Int = Runtime.getRuntime().availableProcessors()

    @OptIn(ExperimentalCoroutinesApi::class)
    val images: CoroutineDispatcher =
        Dispatchers.Default.limitedParallelism((cores / 2).coerceIn(1, 4))

    @OptIn(ExperimentalCoroutinesApi::class)
    val video: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)
}
