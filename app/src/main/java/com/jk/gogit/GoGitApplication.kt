package com.jk.gogit

import android.app.Application
import android.os.Build
import android.widget.Toast
import androidx.core.content.edit
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.SvgDecoder
import com.google.firebase.auth.FirebaseAuth
import com.hoppers.networkmodule.AuthManager
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.GlobalContext.startKoin

class GoGitApplication :
    Application(),
    ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        val sharedPreferences = AuthManager.createEncryptedSharedPreferences(this)
        AuthManager.initialize(
            sharedPreferences,
            onLogout = {
                sharedPreferences.edit { clear() }
                FirebaseAuth.getInstance().signOut()
                showToast()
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

    private fun showToast() {
        Toast
            .makeText(this, "Your session logged out, Please login again ", Toast.LENGTH_SHORT)
            .show()
    }
}
