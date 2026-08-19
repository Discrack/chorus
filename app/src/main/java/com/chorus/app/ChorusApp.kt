package com.chorus.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.chorus.app.data.remote.Http

/**
 * Coil (buat load artwork) dikasih tau supaya pake OkHttpClient yang sama
 * dengan request API. Satu connection pool buat semuanya, bukan dua.
 */
class ChorusApp : Application(), SingletonImageLoader.Factory {
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { Http.client })) }
            .crossfade(true)
            .build()
}
