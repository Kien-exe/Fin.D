package com.haitech.find

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.theme.FinDTheme
import com.haitech.find.core.navigation.RootNavGraph
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FinDTheme {
                Surface(
                    modifier = Modifier.fillMaxSize()
                ) {
                    var toastData by remember { mutableStateOf<ToastData?>(null) }

                    Box(modifier = Modifier.fillMaxSize()) {
                        val navController = rememberNavController()
                        RootNavGraph(navController = navController)

                        // Toast Host overlay — hiển thị Toast trên cùng
                        FinDToastHost(
                            toastData = toastData,
                            onDismiss = { toastData = null }
                        )
                    }
                }
            }
        }
    }
}
