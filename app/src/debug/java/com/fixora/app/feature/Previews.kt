package com.fixora.app.feature
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fixora.app.Load
import com.fixora.app.core.*
import com.fixora.app.core.ui.*

@Preview(name="BN light 320dp",widthDp=320,heightDp=720,showBackground=true)
@Composable private fun BengaliHomePreview() { FixoraTheme(false) { CopyProvider(Language.BN) { FixoraShell(Preferences(onboarded=true),Load.Ready(emptyList()),false,false,{},{},{},{}) } } }
@Preview(name="EN dark",widthDp=390,heightDp=800,showBackground=true)
@Composable private fun EnglishDarkPreview() { FixoraTheme(true) { CopyProvider(Language.EN) { FixoraShell(Preferences(Language.EN,ThemeMode.DARK,true),Load.Ready(emptyList()),false,false,{},{},{},{}) } } }
@Preview(name="BN large font onboarding",widthDp=320,heightDp=720,fontScale=2f,showBackground=true)
@Composable private fun OnboardingPreview() { FixoraTheme(false) { CopyProvider(Language.BN) { Onboarding(Preferences(),false,false,{},{},{}) } } }
@Preview(name="Local storage read error",widthDp=360,heightDp=720)
@Composable private fun FailurePreview() { FixoraTheme(false) { CopyProvider(Language.BN) { FailureScreen{} } } }
@Preview(name="Loading",widthDp=360,heightDp=720)
@Composable private fun LoadingPreview() { FixoraTheme(true) { CopyProvider(Language.EN) { LoadingScreen() } } }
