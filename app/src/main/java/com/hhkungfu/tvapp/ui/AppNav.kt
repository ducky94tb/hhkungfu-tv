package com.hhkungfu.tvapp.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hhkungfu.tvapp.ui.detail.DetailScreen
import com.hhkungfu.tvapp.ui.home.HomeScreen
import com.hhkungfu.tvapp.ui.search.SearchScreen

object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val DETAIL = "detail/{slug}"
    const val PLAYER = "player/{slug}/{postId}/{sv}/{ep}"
    fun detail(slug: String) = "detail/${Uri.encode(slug)}"
    fun player(slug: String, postId: Int, sv: Int, ep: String) = "player/${Uri.encode(slug)}/$postId/$sv/${Uri.encode(ep)}"
}

@Composable
fun AppNav(
    versionName: String,
    onCheckUpdate: () -> Unit,
    playerScreen: @Composable (slug: String, postId: Int, sv: Int, ep: String, onExit: () -> Unit) -> Unit,
) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenMovie = { nav.navigate(Routes.detail(it)) },
                onOpenSearch = { nav.navigate(Routes.SEARCH) },
                versionName = versionName,
                onCheckUpdate = onCheckUpdate,
            )
        }
        composable(Routes.SEARCH) {
            SearchScreen(onOpenMovie = { nav.navigate(Routes.detail(it)) })
        }
        composable(Routes.DETAIL, arguments = listOf(navArgument("slug") { type = NavType.StringType })) { entry ->
            DetailScreen(
                slug = entry.arguments!!.getString("slug")!!,
                onPlay = { slug, postId, sv, ep -> nav.navigate(Routes.player(slug, postId, sv, ep)) },
            )
        }
        composable(
            Routes.PLAYER,
            arguments = listOf(
                navArgument("slug") { type = NavType.StringType },
                navArgument("postId") { type = NavType.IntType },
                navArgument("sv") { type = NavType.IntType },
                navArgument("ep") { type = NavType.StringType },
            ),
        ) { entry ->
            val a = entry.arguments!!
            playerScreen(a.getString("slug")!!, a.getInt("postId"), a.getInt("sv"), a.getString("ep")!!) { nav.popBackStack() }
        }
    }
}
