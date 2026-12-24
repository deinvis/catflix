package com.catflix.ui.settings.pages

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.catflix.R
import com.catflix.ui.components.LocalSnackbarController
import com.catflix.ui.settings.components.OpenSettingsSectionHeader
import com.catflix.ui.settings.components.SettingsScaffold
import com.catflix.ui.theme.Dimens
import com.catflix.ui.tv.TvCompanionPanel

@Composable
fun TvCompanionSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarController = LocalSnackbarController.current

    SettingsScaffold(
        title = "CATFLIX TV",
        onBack = onBack,
        modifier = modifier
    ) { _ ->
        OpenSettingsSectionHeader(title = stringResource(R.string.ui_tv_companion_remote))

        Spacer(modifier = Modifier.height(Dimens.spacing12))

        TvCompanionPanel(
            onShowMessage = { msg -> snackbarController.show(msg) }
        )

        Spacer(modifier = Modifier.height(Dimens.spacing24))
    }
}
