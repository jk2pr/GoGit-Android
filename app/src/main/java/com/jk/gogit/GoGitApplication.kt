package com.jk.gogit

import android.app.Application
import android.widget.Toast
import androidx.core.content.edit
import com.google.firebase.auth.FirebaseAuth
import com.hoppers.networkmodule.AuthManager
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.GlobalContext.startKoin

class GoGitApplication : Application() {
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

    private fun showToast() {
        Toast
            .makeText(this, "Your session logged out, Please login again ", Toast.LENGTH_SHORT)
            .show()
    }
}
