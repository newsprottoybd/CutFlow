package com.clipforge.editor.nav

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.clipforge.editor.data.EditorViewModel
import com.clipforge.editor.ui.editor.EditorScreen
import com.clipforge.editor.ui.editor.ExportScreen
import com.clipforge.editor.ui.home.HomeScreen
import com.clipforge.editor.ui.picker.MediaPickerScreen

object Routes {
    const val HOME = "home"
    const val PICKER = "picker/{fromEditor}"
    const val EDITOR = "editor"
    const val EXPORT = "export"
    fun picker(fromEditor: Boolean) = "picker/$fromEditor"
}

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val vm: EditorViewModel = viewModel()

    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                vm = vm,
                onNewVideo = { vm.newProject(); nav.navigate(Routes.picker(false)) },
                onOpenDraft = { vm.openDraft(it); nav.navigate(Routes.EDITOR) },
            )
        }
        composable(
            Routes.PICKER,
            arguments = listOf(navArgument("fromEditor") { type = NavType.BoolType }),
        ) { entry ->
            val fromEditor = entry.arguments?.getBoolean("fromEditor") ?: false
            MediaPickerScreen(
                onClose = { nav.popBackStack() },
                onAdd = { assets ->
                    vm.addAssets(assets)
                    if (fromEditor) nav.popBackStack()
                    else nav.navigate(Routes.EDITOR) { popUpTo(Routes.HOME) }
                },
            )
        }
        composable(Routes.EDITOR) {
            EditorScreen(
                vm = vm,
                onClose = { vm.saveDraft(); nav.popBackStack(Routes.HOME, false) },
                onAddMedia = { nav.navigate(Routes.picker(true)) },
                onExport = { nav.navigate(Routes.EXPORT) },
            )
        }
        composable(Routes.EXPORT) {
            ExportScreen(
                vm = vm,
                onBack = { nav.popBackStack() },
                onDone = { vm.saveDraft(); nav.popBackStack(Routes.HOME, false) },
            )
        }
    }
}
