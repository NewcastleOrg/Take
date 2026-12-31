package org.telegram.messenger.aex

import android.content.Context
import android.content.DialogInterface
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup.MarginLayoutParams
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import org.telegram.messenger.AccountInstance
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.messenger.UserConfig
import org.telegram.tgnet.TLRPC
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.EditTextBoldCursor
import org.telegram.ui.Components.LayoutHelper

object aexDialogs {
  @JvmStatic
    fun createDeleteAllYourMessagesAlert(
        currentAccount: Int,
        dialogId: Long,
        context: Context
    ) {

        fun create(text: String, callback: () -> Unit) {
            val builder = AlertDialog.Builder(context)
            builder.setTitle(LocaleController.getString(R.string.DeleteAllYourMessages))
            builder.setMessage(AndroidUtilities.replaceTags(text))

            builder.setPositiveButton(
                LocaleController.getString(R.string.OK),
                { _: DialogInterface?, _: Int -> callback() })
            builder.setNegativeButton(
                LocaleController.getString(R.string.Cancel),
                null)
            val dialog = builder.show()
            val button = dialog.getButton(DialogInterface.BUTTON_POSITIVE) as TextView
            button.setTextColor(Theme.getColor(Theme.key_text_RedBold))
        }

        val messagesController = AccountInstance.getInstance(currentAccount).messagesController
        val meId = UserConfig.getInstance(UserConfig.selectedAccount).clientUserId

        fun deleteFor(to: Long, found: ArrayList<TLRPC.Message>) {
            val messages: java.util.ArrayList<Int> = ArrayList(found.map { it.id })
            AndroidUtilities.runOnUIThread {
                messagesController.deleteMessages(
                    messages,
                    null,
                    null,
                    to,
                    0,
                    true,
                    0)
            }
        }

        create(
            LocaleController.getString(R.string.DeleteAllYourMessagesInfo)
        ) {
            create(LocaleController.getString(R.string.DeleteAllYourMessagesReallySure)) {
                val dialogPeer = messagesController.getInputPeer(dialogId)
                val mePeer = messagesController.getInputPeer(meId)
                aexApi.searchAllMessages(
                    currentAccount,
                    dialogPeer,
                    mePeer,
                    { found: ArrayList<TLRPC.Message> -> deleteFor(dialogId, found) },
                    {
                        // Check migrated.
                        if (dialogPeer.channel_id != 0L) {
                            aexApi.fullChannel(
                                currentAccount,
                                dialogPeer.channel_id
                            ) { full: TLGen_messages_ChatFull ->
                                val migratedFrom = full.full_chat.migrated_from_chat_id
                                if (migratedFrom == 0L) {
                                    return@fullChannel
                                }
                                aexApi.searchAllMessages(
                                    currentAccount,
                                    messagesController.getInputPeer(-migratedFrom),
                                    mePeer,
                                    { found: ArrayList<TLRPC.Message> -> deleteFor(-migratedFrom, found) },
                                    {}
                                )
                            }
                        }
                    }
                )

            }
        }
    }

}
