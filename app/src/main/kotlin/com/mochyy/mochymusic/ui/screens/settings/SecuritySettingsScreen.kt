// settings > security & privacy: the passcode lock, hiding from screenshots, blocking audio recording, allowing http and unverified script modules, all off until turned on

package com.mochyy.mochymusic.ui.screens.settings

import android.os.Build
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.BlockAudioCaptureKey
import com.mochyy.mochymusic.constants.DisableScreenshotKey
import com.mochyy.mochymusic.constants.AllowHttpKey
import com.mochyy.mochymusic.constants.AllowLocalNetworkKey
import com.mochyy.mochymusic.modules.security.UnverifiedCode
import com.mochyy.mochymusic.profiles.Profiles
import com.mochyy.mochymusic.ui.component.LocalZoomOutOverlayState
import com.mochyy.mochymusic.ui.component.SettingsItem
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import com.mochyy.mochymusic.ui.component.SubSettingsSearchBar
import com.mochyy.mochymusic.ui.screens.profiles.PasscodeChange
import com.mochyy.mochymusic.ui.screens.profiles.showBackupQuestionSheet
import com.mochyy.mochymusic.ui.screens.profiles.showPasscodeSheet
import com.mochyy.mochymusic.ui.screens.settings.modules.showAllowUnverifiedSheet
import com.mochyy.mochymusic.utils.rememberPreference

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.mochyy.mochymusic.ui.screens.dragon.DragonAccountViewModel

const val SecuritySettingsRoute = "security_settings"

@Composable
fun SecuritySettingsScreen(navController: NavController) {
    var query by remember { mutableStateOf("") }
    val accountVm: DragonAccountViewModel = hiltViewModel()
    val socialState by accountVm.socialState.collectAsState()
    val context = LocalContext.current

    var showEmailDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showDetailsDialog by remember { mutableStateOf(false) }

    SubSettingsScaffold(
        title = stringResource(R.string.security_settings),
        onBack = { navController.navigateUp() },
        searchBar = { SubSettingsSearchBar(query = query, onQueryChange = { query = it }) },
    ) {
        SettingsSection(
            "Dragon Account & Login",
            dragonAccountItems(
                email = socialState.profile.linkedEmail,
                uid = socialState.profile.uid,
                hasPassword = socialState.profile.passwordHash.isNotBlank(),
                onChangeEmail = { showEmailDialog = true },
                onChangePassword = { showPasswordDialog = true },
                onMoreDetails = { showDetailsDialog = true },
                onOpenLoginScreen = { navController.navigate("dragon_account") },
            ).matching(query),
        )
        SettingsSection(stringResource(R.string.security_section_lock), lockItems().matching(query))
        SettingsSection(stringResource(R.string.security_section_privacy), privacyItems().matching(query))
        SettingsSection(stringResource(R.string.security_section_network), networkItems().matching(query))
        SettingsSection(stringResource(R.string.security_section_modules), moduleItems().matching(query))
        Spacer(Modifier.height(140.dp))
    }

    if (showEmailDialog) {
        ChangeEmailDialog(
            currentEmail = socialState.profile.linkedEmail,
            requiresPassword = socialState.profile.passwordHash.isNotBlank(),
            onDismiss = { showEmailDialog = false },
            onSave = { newEmail, pass ->
                accountVm.changeEmail(socialState.syncServerUrl, newEmail, pass) { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (ok) showEmailDialog = false
                }
            },
        )
    }

    if (showPasswordDialog) {
        ChangePasswordDialog(
            hasExisting = socialState.profile.passwordHash.isNotBlank(),
            onDismiss = { showPasswordDialog = false },
            onSave = { oldPass, newPass ->
                accountVm.changePassword(socialState.syncServerUrl, oldPass, newPass) { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (ok) showPasswordDialog = false
                }
            },
        )
    }

    if (showDetailsDialog) {
        MoreLoginDetailsDialog(
            uid = socialState.profile.uid,
            displayName = socialState.profile.displayName,
            username = socialState.profile.username,
            bio = socialState.profile.bio,
            recoveryPhone = socialState.profile.recoveryPhone,
            securityQuestion = socialState.profile.securityQuestion,
            onDismiss = { showDetailsDialog = false },
            onSave = { name, user, bio, phone, question, answer ->
                accountVm.updateMoreLoginDetails(
                    socialState.syncServerUrl, name, user, bio, phone, question, answer,
                ) { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (ok) showDetailsDialog = false
                }
            },
        )
    }
}

@Composable
private fun dragonAccountItems(
    email: String,
    uid: String,
    hasPassword: Boolean,
    onChangeEmail: () -> Unit,
    onChangePassword: () -> Unit,
    onMoreDetails: () -> Unit,
    onOpenLoginScreen: () -> Unit,
): List<SettingsItem> = listOf(
    linkItem(
        key = "Change Gmail / email ID",
        title = "Change Gmail / email ID",
        icon = painterResource(R.drawable.account),
        value = if (email.isNotBlank()) "Current: $email" else "Add a Gmail to log in & recover your account",
        onClick = onChangeEmail,
    ),
    linkItem(
        key = "Change password",
        title = if (hasPassword) "Change password / PIN" else "Set login password / PIN",
        icon = painterResource(R.drawable.key),
        value = if (hasPassword) "Password protected (SHA-256 hashed)" else "Lock your UID & cloud backups privately",
        onClick = onChangePassword,
    ),
    linkItem(
        key = "More login details",
        title = "More login details",
        icon = painterResource(R.drawable.info),
        value = "UID: $uid · username, phone hint & security question",
        onClick = onMoreDetails,
    ),
    linkItem(
        key = "Account login & Google storage",
        title = "Account login & Google storage",
        icon = painterResource(R.drawable.cloud),
        value = "Log in, back up & restore using your Google Sheet / Drive",
        onClick = onOpenLoginScreen,
    ),
)

@Composable
private fun ChangeEmailDialog(
    currentEmail: String,
    requiresPassword: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var email by remember(currentEmail) { mutableStateOf(currentEmail) }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Gmail / Email ID") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("New Gmail / email address") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (requiresPassword) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Current password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(email, password) },
                enabled = email.contains("@"),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ChangePasswordDialog(
    hasExisting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var oldPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (hasExisting) "Change Password" else "Set Login Password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hasExisting) {
                    OutlinedTextField(
                        value = oldPass,
                        onValueChange = { oldPass = it },
                        label = { Text("Current password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it },
                    label = { Text("New password (4+ chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmPass,
                    onValueChange = { confirmPass = it },
                    label = { Text("Confirm new password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(oldPass, newPass) },
                enabled = newPass.trim().length >= 4 && newPass == confirmPass,
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun MoreLoginDetailsDialog(
    uid: String,
    displayName: String,
    username: String,
    bio: String,
    recoveryPhone: String,
    securityQuestion: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit,
) {
    var name by remember(displayName) { mutableStateOf(displayName) }
    var user by remember(username) { mutableStateOf(username) }
    var bioText by remember(bio) { mutableStateOf(bio) }
    var phone by remember(recoveryPhone) { mutableStateOf(recoveryPhone) }
    var question by remember(securityQuestion) { mutableStateOf(securityQuestion) }
    var answer by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("More Login Details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("UID: $uid (permanent)", fontFamily = FontFamily.Monospace)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username (@handle)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Recovery phone / note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("Security question (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = answer, onValueChange = { answer = it }, label = { Text("Security answer (leave blank to keep)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bioText, onValueChange = { bioText = it }, label = { Text("Bio / short note") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, user, bioText, phone, question, answer) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// the same passcode a profile has, so it locks mochy at start through the who's listening screen
@Composable
private fun lockItems(): List<SettingsItem> {
    val overlay = LocalZoomOutOverlayState.current
    val profiles by Profiles.profiles.collectAsState()
    val activeId by Profiles.activeId.collectAsState()
    val active = profiles.firstOrNull { it.id == activeId } ?: return emptyList()
    val locked = active.hasPasscode
    return listOf(
        switchItem(
            key = "Passcode lock",
            title = stringResource(R.string.security_passcode_lock),
            icon = painterResource(R.drawable.lock),
            checked = locked,
            // the switch only moves once the sheet has set or removed the passcode
            onCheckedChange = { on -> overlay.showPasscodeSheet(active.id, if (on) PasscodeChange.Set else PasscodeChange.Remove) },
        ),
        linkItem(
            key = "Change passcode",
            title = stringResource(R.string.profiles_change_passcode),
            icon = painterResource(R.drawable.key),
            onClick = { overlay.showPasscodeSheet(active.id, PasscodeChange.Change) },
            visible = locked,
            isSubOption = true,
        ),
        linkItem(
            key = "Backup question",
            title = stringResource(if (active.hasBackupQuestion) R.string.profiles_change_backup_question else R.string.profiles_add_backup_question),
            icon = painterResource(R.drawable.info),
            onClick = { overlay.showBackupQuestionSheet(active.id) },
            visible = locked,
            isSubOption = true,
        ),
    )
}

@Composable
private fun privacyItems(): List<SettingsItem> {
    val (hidden, setHidden) = rememberPreference(DisableScreenshotKey, defaultValue = false)
    val (blockAudio, setBlockAudio) = rememberPreference(BlockAudioCaptureKey, defaultValue = false)
    return listOf(
        switchItem(
            key = "Hide from screenshots",
            title = stringResource(R.string.disable_screenshot),
            icon = painterResource(R.drawable.screenshot),
            checked = hidden,
            onCheckedChange = setHidden,
        ),
        // other apps can only record what's playing from android 10 on, so there's nothing to block before it
        switchItem(
            key = "Block audio recording",
            title = stringResource(R.string.security_block_audio),
            icon = painterResource(R.drawable.mic),
            checked = blockAudio,
            onCheckedChange = setBlockAudio,
            visible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
        ),
    )
}

@Composable
private fun networkItems(): List<SettingsItem> {
    val (allowHttp, setAllowHttp) = rememberPreference(AllowHttpKey, defaultValue = false)
    val (allowLocalNetwork, setAllowLocalNetwork) = rememberPreference(AllowLocalNetworkKey, defaultValue = false)
    return listOf(
        switchItem(
            key = "Allow HTTP",
            title = stringResource(R.string.security_allow_http),
            icon = painterResource(R.drawable.web_link),
            checked = allowHttp,
            onCheckedChange = setAllowHttp,
        ),
        switchItem(
            key = "Local network & Tailscale",
            title = stringResource(R.string.module_local_network),
            icon = painterResource(R.drawable.network_node),
            checked = allowLocalNetwork,
            onCheckedChange = setAllowLocalNetwork,
        ),
    )
}

// script modules signed by someone else stay blocked until the person types their way through two warnings, for a week or for good
@Composable
private fun moduleItems(): List<SettingsItem> {
    val context = LocalContext.current
    val overlay = LocalZoomOutOverlayState.current
    val until by UnverifiedCode.allowedUntil(context).collectAsState()
    val allowed = until > System.currentTimeMillis()
    val endsOn = remember(until) { if (!allowed || until == UnverifiedCode.Forever) "" else DateUtils.formatDateTime(context, until, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME) }
    return listOf(
        switchItem(
            key = "Allow untrusted script modules",
            title = stringResource(R.string.security_allow_unverified),
            icon = painterResource(R.drawable.puzzle),
            checked = allowed,
            // turning it on only sticks once both warnings have their yes, turning it off needs nothing
            onCheckedChange = { on ->
                if (on) overlay.showAllowUnverifiedSheet { forAWeek -> UnverifiedCode.allow(context, forAWeek) } else UnverifiedCode.turnOff(context)
            },
            description = when {
                !allowed -> stringResource(R.string.security_allow_unverified_off)
                until == UnverifiedCode.Forever -> stringResource(R.string.security_allow_unverified_on)
                else -> stringResource(R.string.security_allow_unverified_until, endsOn)
            },
        ),
    )
}
