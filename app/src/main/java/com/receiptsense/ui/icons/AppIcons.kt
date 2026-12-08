package com.receiptsense.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One place for the icons the screens use, so a missing icon in the extended set is a
 * one-line fix rather than a hunt across the UI.
 */
object AppIcons {
    val home: ImageVector = Icons.Outlined.Home
    val homeFilled: ImageVector = Icons.Filled.Home
    val purchases: ImageVector = Icons.AutoMirrored.Outlined.ReceiptLong
    val purchasesFilled: ImageVector = Icons.AutoMirrored.Filled.ReceiptLong
    val deadlines: ImageVector = Icons.Outlined.Event
    val deadlinesFilled: ImageVector = Icons.Filled.Event
    /** A claim file, not a spanner: claims are filed, tracked and resolved. */
    val claims: ImageVector = Icons.AutoMirrored.Outlined.FactCheck
    val claimsFilled: ImageVector = Icons.AutoMirrored.Filled.FactCheck
    val search: ImageVector = Icons.Outlined.Search
    val searchFilled: ImageVector = Icons.Filled.Search
    val shieldFilled: ImageVector = Icons.Filled.Shield
    val verifiedFilled: ImageVector = Icons.Filled.VerifiedUser

    val add: ImageVector = Icons.Filled.Add
    val addPhoto: ImageVector = Icons.Outlined.AddAPhoto
    val back: ImageVector = Icons.AutoMirrored.Outlined.ArrowBack
    val chevronRight: ImageVector = Icons.Outlined.ChevronRight
    val expandMore: ImageVector = Icons.Outlined.ExpandMore
    val expandLess: ImageVector = Icons.Outlined.ExpandLess
    val category: ImageVector = Icons.Outlined.Category
    val close: ImageVector = Icons.Outlined.Close
    val check: ImageVector = Icons.Outlined.Check
    val checkCircle: ImageVector = Icons.Outlined.CheckCircle
    val delete: ImageVector = Icons.Outlined.Delete
    val edit: ImageVector = Icons.Outlined.Edit
    val more: ImageVector = Icons.Outlined.MoreVert
    val archive: ImageVector = Icons.Outlined.Archive
    val unarchive: ImageVector = Icons.Outlined.Unarchive
    val openInNew: ImageVector = Icons.AutoMirrored.Outlined.OpenInNew
    val snooze: ImageVector = Icons.Outlined.Snooze

    val camera: ImageVector = Icons.Outlined.CameraAlt
    val gallery: ImageVector = Icons.Outlined.PhotoLibrary
    val pdf: ImageVector = Icons.Outlined.PictureAsPdf
    val document: ImageVector = Icons.Outlined.Description
    val folder: ImageVector = Icons.Outlined.Folder
    val save: ImageVector = Icons.Outlined.Save
    val share: ImageVector = Icons.Outlined.Share
    val upload: ImageVector = Icons.Outlined.Upload
    val restore: ImageVector = Icons.Outlined.Restore

    val lock: ImageVector = Icons.Outlined.Lock
    val shield: ImageVector = Icons.Outlined.Shield
    val verified: ImageVector = Icons.Outlined.VerifiedUser
    val offline: ImageVector = Icons.Outlined.OfflinePin
    val star: ImageVector = Icons.Outlined.Star
    val pro: ImageVector = Icons.Outlined.WorkspacePremium

    val settings: ImageVector = Icons.Outlined.Settings
    val tune: ImageVector = Icons.Outlined.Tune
    val notifications: ImageVector = Icons.Outlined.Notifications
    val person: ImageVector = Icons.Outlined.Person
    val email: ImageVector = Icons.Outlined.Email
    val phone: ImageVector = Icons.Outlined.Phone
    val store: ImageVector = Icons.Outlined.Store
    val bag: ImageVector = Icons.Outlined.ShoppingBag
    val calendar: ImageVector = Icons.Outlined.CalendarToday
    val schedule: ImageVector = Icons.Outlined.Schedule

    val warning: ImageVector = Icons.Outlined.Warning
    val error: ImageVector = Icons.Outlined.ErrorOutline
    val info: ImageVector = Icons.Outlined.Info
}
