package com.homescapestool.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import com.homescapestool.app.ui.AppRoot
import com.homescapestool.app.ui.StudioViewModel

class MainActivity : ComponentActivity() {

    private lateinit var vm: StudioViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        vm = ViewModelProvider(this)[StudioViewModel::class.java]
        setContent {
            AppRoot(vm)
        }
    }
}
