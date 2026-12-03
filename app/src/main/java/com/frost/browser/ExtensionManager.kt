package com.frost.browser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

data class InstallPromptRequest(
    val extension: WebExtension,
    val permissions: List<String>,
    val origins: List<String>,
    val result: GeckoResult<WebExtension.PermissionPromptResponse>
)

data class ActiveExtensionPopup(
    val title: String,
    val session: GeckoSession
)

class ExtensionManager(private val runtime: GeckoRuntime) {

    val installedExtensions = mutableStateListOf<WebExtension>()
    val actionsByExtensionId = mutableStateMapOf<String, WebExtension.Action>()

    var pendingInstallPrompt by mutableStateOf<InstallPromptRequest?>(null)
        private set

    var activePopup by mutableStateOf<ActiveExtensionPopup?>(null)
        private set

    private val actionDelegate = object : WebExtension.ActionDelegate {
        override fun onBrowserAction(
            extension: WebExtension,
            session: GeckoSession?,
            action: WebExtension.Action
        ) {
            actionsByExtensionId[extension.id] = action
        }

        override fun onPageAction(
            extension: WebExtension,
            session: GeckoSession?,
            action: WebExtension.Action
        ) {
            actionsByExtensionId[extension.id] = action
        }

        override fun onTogglePopup(
            extension: WebExtension,
            action: WebExtension.Action
        ): GeckoResult<GeckoSession> {
            return openPopupSession(extension)
        }

        override fun onOpenPopup(
            extension: WebExtension,
            action: WebExtension.Action
        ): GeckoResult<GeckoSession> {
            return openPopupSession(extension)
        }
    }

    init {
        val controller = runtime.webExtensionController

        controller.setPromptDelegate(object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension,
                permissions: Array<String>,
                origins: Array<String>
            ): GeckoResult<WebExtension.PermissionPromptResponse> {
                val result = GeckoResult<WebExtension.PermissionPromptResponse>()
                pendingInstallPrompt = InstallPromptRequest(
                    extension = extension,
                    permissions = permissions.toList(),
                    origins = origins.toList(),
                    result = result
                )
                return result
            }
        })

        controller.setAddonManagerDelegate(object : WebExtensionController.AddonManagerDelegate {
            override fun onInstalled(extension: WebExtension) {
                attachActionDelegate(extension)
                refreshInstalled()
            }

            override fun onUninstalled(extension: WebExtension) {
                actionsByExtensionId.remove(extension.id)
                refreshInstalled()
            }
        })

        refreshInstalled()
    }

    fun refreshInstalled() {
        runtime.webExtensionController.list().accept { list ->
            val items = list.orEmpty()
            installedExtensions.clear()
            installedExtensions.addAll(items)
            items.forEach(::attachActionDelegate)
        }
    }

    private fun attachActionDelegate(extension: WebExtension) {
        if (!extension.isBuiltIn) {
            extension.setActionDelegate(actionDelegate)
        }
    }

    fun resolveInstallPrompt(granted: Boolean, allowInPrivate: Boolean = false) {
        val request = pendingInstallPrompt ?: return
        pendingInstallPrompt = null
        request.result.complete(
            WebExtension.PermissionPromptResponse(granted, allowInPrivate)
        )
    }

    fun triggerExtensionAction(extensionId: String) {
        actionsByExtensionId[extensionId]?.click()
    }

    fun closePopup() {
        activePopup?.session?.close()
        activePopup = null
    }

    private fun openPopupSession(extension: WebExtension): GeckoResult<GeckoSession> {
        activePopup?.session?.close()

        val popupSession = GeckoSession().apply {
            contentDelegate = object : GeckoSession.ContentDelegate {
                override fun onCloseRequest(session: GeckoSession) {
                    closePopup()
                }
            }
            open(runtime)
        }

        activePopup = ActiveExtensionPopup(
            title = extension.metaData.name ?: extension.id,
            session = popupSession
        )
        return GeckoResult.fromValue(popupSession)
    }
}
