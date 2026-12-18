package com.jk.gogit

import android.app.Application
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.edit
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.SvgDecoder
import com.google.firebase.auth.FirebaseAuth
import com.hoppers.networkmodule.AuthManager
import com.hoppers.networkmodule.LogoutReason
import com.hoppers.networkmodule.network.clearCachedAuthTokens
import com.jk.gogit.navigation.FileContentCache
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.GlobalContext.startKoin

class GoGitApplication :
    Application(),
    ImageLoaderFactory {
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        val sharedPreferences = AuthManager.createEncryptedSharedPreferences(this)
        AuthManager.initialize(
            sharedPreferences,
            onLogout = { reason ->
                sharedPreferences.edit { clear() }
                FirebaseAuth.getInstance().signOut()
                FileContentCache.clear()
                clearCachedAuthTokens()
                Coil.imageLoader(this@GoGitApplication).memoryCache?.clear()
                when (reason) {
                    LogoutReason.SESSION_EXPIRED ->
                        showToast("Your session expired. Please sign in again.")
                    LogoutReason.USER_REQUESTED -> Unit
                }
            },
        )
        startKoin {
            androidLogger()
            androidContext(this@GoGitApplication)
            modules(appModule)
        }
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader
            .Builder(this)
            .components {
                add(SvgDecoder.Factory())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }.crossfade(true)
            .build()

    private fun showToast(message: String) {
        val show = {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            show()
        } else {
            mainHandler.post(show)
        }
    }
}
