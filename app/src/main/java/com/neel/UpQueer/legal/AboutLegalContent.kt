package com.neel.UpQueer.legal

import com.neel.UpQueer.BuildConfig

/**
 * Centralized, easy-to-update content and official link configuration for QueerUp's About & Legal screen.
 * Replace the bracketed placeholders below with your verified official URLs and entity details before store submission.
 */
object AboutLegalConfig {
    const val PRIVACY_POLICY_URL = "[OFFICIAL_PRIVACY_POLICY_URL]"
    const val TERMS_URL = "https://www.termsfeed.com/live/4b0f1693-b244-4c95-b6d5-a3744a6a8c07"
    const val ACCOUNT_DELETION_URL = "[OFFICIAL_ACCOUNT_DELETION_URL]"
    const val SUPPORT_EMAIL = "neel77786@gmail.com"
    const val SUPPORT_WEBSITE_URL = "[OFFICIAL_SUPPORT_URL]"
    const val DEVELOPER_ENTITY = "[OFFICIAL_DEVELOPER_OR_COMPANY_NAME]"
    const val DEVELOPER_ADDRESS = "[OFFICIAL_BUSINESS_OR_CONTACT_ADDRESS]"
    const val EFFECTIVE_DATE = "[YYYY-MM-DD]"

    fun isLiveUrl(value: String): Boolean =
        value.startsWith("https://", ignoreCase = true) && !value.contains("[")
}

data class LegalSectionItem(
    val id: String,
    val number: Int,
    val title: String,
    val summary: String,
    val paragraphs: List<String>
)

object AboutLegalContent {

    fun sections(): List<LegalSectionItem> = listOf(
        LegalSectionItem(
            id = "about",
            number = 1,
            title = "About QueerUp",
            summary = "18+ LGBTQ+ nearby discovery, chat & private vault",
            paragraphs = listOf(
                "QueerUp is an 18+ social discovery and dating application built for LGBTQ+ adults to connect with people nearby.",
                "Core features currently available in the app include Nearby profile discovery, Taps & Profile Views activity, real-time direct Chat (text, photos, and approximate location sharing), 1-on-1 Video Calls, and a 4-digit PIN-protected Secret Space album.",
                "QueerUp is designed with user safety controls including user blocking, profile reporting, admin moderation, and adjustable discovery visibility."
            )
        ),
        LegalSectionItem(
            id = "terms",
            number = 2,
            title = "Terms & Conditions",
            summary = "Eligibility, acceptable use & moderation rules",
            paragraphs = listOf(
                "Effective Date: ${AboutLegalConfig.EFFECTIVE_DATE}",
                "1. Eligibility (18+ Only): You must be at least 18 years old and legally able to form a binding agreement in your jurisdiction to create or use a QueerUp account.",
                "2. Account Responsibility: You are responsible for keeping your login credentials (Email/OTP or Google Sign-In) and your 4-digit Secret Space PIN confidential, and for all activity under your account.",
                "3. User Content & Conduct: You retain responsibility for photos, bio text, messages, and call behavior. Uploading illegal, non-consensual, abusive, or minor-related content is strictly prohibited.",
                "4. Moderation & Enforcement: QueerUp reserves the right to review reported profiles/content and suspend or permanently ban accounts that violate these Terms or Community Guidelines.",
                "5. Service Availability & Termination: You may stop using QueerUp and delete your account at any time from within the app or via the official account deletion webpage once published.",
                "Official Terms URL: ${AboutLegalConfig.TERMS_URL}"
            )
        ),
        LegalSectionItem(
            id = "privacy",
            number = 3,
            title = "Privacy Policy & Age+18",
            summary = "18+ enforcement, data flows & Google Play Data Safety alignment",
            paragraphs = listOf(
                "Effective Date: ${AboutLegalConfig.EFFECTIVE_DATE}",
                "1. Strict 18+ Age Policy: QueerUp enforces an 18+ age gate during profile creation (requiring birth year / age 18 or older) and provides reporting tools specifically for suspected minors. Accounts identified as belonging to minors are subject to immediate removal.",
                "2. Account & Authentication Data: Depending on your chosen sign-in method, Firebase Authentication processes your email address, OTP verification status/hashes (stored in your private owner-only user record), or Google Sign-In ID token via Android Credential Manager.",
                "3. Profile & User-Generated Content: Cloud Firestore stores your public discovery profile (User ID tag, display name, age, bio, intent, optional role, online status, optional avatar image, and approximate coordinates if permitted), your private settings, Secret Space vault photos (owner-only), taps, chat messages, block records, and user reports.",
                "4. Location Data: Approximate/device location is requested only in the foreground when you grant location permission, solely to show Nearby members and distance. QueerUp does not collect background location.",
                "5. Real-Time Calls & Ads SDKs: 1-on-1 video calls use LiveKit/WebRTC media streams. Advertisements are served via Google AdMob, which may process device advertising identifiers and ad interaction signals in accordance with Google's policies.",
                "6. Security & Legal Compliance Logs: To protect users from fraud, harassment, or illegal activity and to comply with valid legal/law-enforcement requests, QueerUp records your public IP address, basic device information (manufacturer, brand, model, OS version, app version, timezone), and login timestamps in a restricted admin-only security audit log. QueerUp never collects restricted hardware IDs (such as IMEI, MAC address, or serial number) and never displays IP or device details to other members.",
                "7. Your Controls: You can turn off Nearby visibility ('Show Me in Nearby'), hide distance, block/unblock users, delete Secret Space photos, or permanently delete your account at any time.",
                "Official Privacy Policy URL: ${AboutLegalConfig.PRIVACY_POLICY_URL}"
            )
        ),
        LegalSectionItem(
            id = "guidelines",
            number = 4,
            title = "Community Guidelines",
            summary = "Safety standards, reporting & ongoing moderation",
            paragraphs = listOf(
                "• Adults Only (18+): No minors are permitted on QueerUp under any circumstances. Report suspected underage accounts immediately.",
                "• No Nudity or Explicit Public Photos: Public profile photos are screened and must not contain explicit nudity. Keep private media consensual.",
                "• Respect & Consent: Harassment, bullying, hate speech, threats, blackmail, doxxing, or non-consensual sharing of messages/photos are strictly prohibited.",
                "• No Spam, Scams, or Impersonation: Fake profiles, financial scams, phishing links, and commercial solicitation are not allowed.",
                "• Blocking & Reporting: You can block any user from their profile or chat to immediately hide them and block further messages/calls, and submit a report for admin moderation review."
            )
        ),
        LegalSectionItem(
            id = "permissions",
            number = 5,
            title = "Permissions & Why We Need Them",
            summary = "Contextual permissions only — no background location",
            paragraphs = listOf(
                "QueerUp requests permissions contextually when you choose to use a feature, and does not request background location:",
                "• Camera: Used for taking/updating profile photos and streaming video during 1-on-1 video calls.",
                "• Microphone: Used for transmitting your voice during audio/video calls.",
                "• Photos / Media: Used to select images from your device for your profile photo, chat messages, Quick Gallery, and Secret Album.",
                "• Location (Foreground Only): Used for Nearby profile discovery and calculating approximate distance between members.",
                "• Notifications: Used to alert you about incoming chat messages, taps, and incoming video call invitations.",
                "• Internet: Required for authentication, cloud profile sync, real-time chat, video calling, and loading ads."
            )
        ),
        LegalSectionItem(
            id = "ads_subscriptions",
            number = 6,
            title = "Advertisements & Subscriptions",
            summary = "Google AdMob formats & current free/ad-supported model",
            paragraphs = listOf(
                "• Advertisements (Google AdMob): QueerUp displays Banner Ads (Secret Album, Chat List, Chat Inbox), Native Advanced Ads (Nearby and Taps/Viewed screens), frequency-capped Interstitial Ads during chat messaging, and optional Rewarded Ads.",
                "• Rewarded Ad Theme Unlock: The Monochrome B&W theme can be unlocked voluntarily by watching 1 short Rewarded Ad (active for up to 7 days, or until you switch back to Dark/Light theme). Watching rewarded ads is completely optional and never forced.",
                "• Subscriptions & Paid Purchases: QueerUp does not currently offer paid subscriptions or Google Play Billing in-app purchases in this version."
            )
        ),
        LegalSectionItem(
            id = "account_deletion",
            number = 7,
            title = "Account Deletion",
            summary = "Delete your account in-app or via official web link",
            paragraphs = listOf(
                "You can permanently delete your QueerUp account at any time using the 'Delete My Account' button below.",
                "In-app deletion removes your Secret Space vault photos, your public discovery profile, your private user settings document, and your Firebase Authentication account. (For security, Firebase may ask you to sign out and sign back in if your login session is old.)",
                "External Web Deletion Page: ${AboutLegalConfig.ACCOUNT_DELETION_URL}"
            )
        ),
        LegalSectionItem(
            id = "contact_support",
            number = 8,
            title = "Contact & Support",
            summary = "Support channels & safety escalation",
            paragraphs = listOf(
                "For account help, safety concerns, privacy inquiries, or data deletion requests, contact our support team using the official details below:",
                "• Support Email: ${AboutLegalConfig.SUPPORT_EMAIL}",
                "• Support / Help Page: ${AboutLegalConfig.SUPPORT_WEBSITE_URL}",
                "For urgent user safety issues inside the app, please use the Block & Report option directly on the user's profile or chat."
            )
        ),
        LegalSectionItem(
            id = "developer_info",
            number = 9,
            title = "App Version & Developer Information",
            summary = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            paragraphs = listOf(
                "• App Name: QueerUp",
                "• App Version: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                "• Developer / Publisher: ${AboutLegalConfig.DEVELOPER_ENTITY}",
                "• Contact Address: ${AboutLegalConfig.DEVELOPER_ADDRESS}"
            )
        )
    )
}
