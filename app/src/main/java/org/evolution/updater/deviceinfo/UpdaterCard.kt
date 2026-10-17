/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.evolution.updater.deviceinfo

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.android.settingslib.spa.debug.UiModePreviews
import com.android.settingslib.spa.framework.theme.SettingsDimension
import com.android.settingslib.spa.framework.theme.SettingsShape.CornerExtraLarge1
import com.android.settingslib.spa.framework.theme.SettingsSpace
import com.android.settingslib.spa.framework.theme.SettingsTheme
import org.evolution.updater.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdaterCard(
    buildVersion: String,
    androidVersion: String,
    buildDate: String,
    securityPatch: String,
    modifier: Modifier = Modifier,
    shape: Shape = CornerExtraLarge1,
    // For narrow, short panes such as TVs': less space, and info that wraps to a new line
    compact: Boolean = false,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(R.drawable.ic_evolution_logo),
                contentDescription = stringResource(R.string.brand_name),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = SettingsDimension.paddingLarge,
                        top = SettingsDimension.paddingLarge,
                        end = SettingsDimension.paddingLarge,
                    ),
            )

            if (!compact) {
                Spacer(modifier = Modifier.height(SettingsSpace.medium5))
            }

            val infoModifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = SettingsDimension.paddingLarge,
                    vertical = SettingsDimension.paddingLarge,
                )
            val infoSpacing = Arrangement.spacedBy(SettingsDimension.paddingLarge)
            val info: @Composable () -> Unit = {
                InfoColumn(
                    label = stringResource(R.string.header_build_version, buildVersion),
                    value = stringResource(R.string.header_android_version, androidVersion),
                )
                InfoColumn(
                    label = stringResource(R.string.build_date),
                    value = buildDate,
                )
                InfoColumn(
                    label = stringResource(R.string.security_update),
                    value = securityPatch,
                )
            }
            if (compact) {
                // Narrow panes: move a column to the next line rather than squeezing it
                FlowRow(
                    modifier = infoModifier,
                    horizontalArrangement = infoSpacing,
                    verticalArrangement = infoSpacing,
                ) { info() }
            } else {
                Row(modifier = infoModifier, horizontalArrangement = infoSpacing) { info() }
            }
        }
    }
}

@Composable
private fun InfoColumn(
    label: String,
    value: String,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(SettingsSpace.extraSmall2),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Normal,
            ),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@UiModePreviews
@Composable
private fun UpdaterCardPreview() {
    SettingsTheme {
        UpdaterCard(
            buildVersion = "23.2",
            androidVersion = "16",
            buildDate = "Feb 20",
            securityPatch = "Feb 2026",
            modifier = Modifier.padding(SettingsDimension.itemPadding),
        )
    }
}
