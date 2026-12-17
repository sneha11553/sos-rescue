<div align="center">
  
# 🚨 SOS Rescue 
**Your Personal Emergency & Safety Companion**

[![Kotlin](https://img.shields.io/badge/Kotlin-B125EA?style=for-the-badge&logo=kotlin&logoColor=white)](#)
[![Android](https://img.shields.io/badge/Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-4285F4?style=for-the-badge&logo=google&logoColor=white)](#)

*An Android-based application designed to help users quickly alert their trusted contacts during dangerous situations. Providing real-time location tracking, automatic calling, and hands-free trigger options for instant help.*

</div>

<br>

## ✨ Features

| Feature | Description |
| :--- | :--- |
| 📍 **Live Location** | Sends your real-time GPS location directly to your emergency contacts. |
| 📞 **Auto-Calling** | Intelligently dials saved contacts one by one and **stops** calling once someone answers. |
| 💬 **SMS Alerts** | Instantly dispatches an SOS text message containing a link to your live location. |
| 🎤 **Voice Activation** | Hands-free trigger—just say a keyword like *"Help"* or *"SOS"*. |
| 📳 **Shake Detection** | Activate the SOS sequence simply by vigorously shaking your phone. |
| ⏱️ **Hold-to-Activate** | Prevents accidental triggers via a safe 3-second hold button. |
| 🔔 **Background Ready**| A robust foreground service keeps the app active even when minimized or locked. |

---

## 🚀 How It Works

1. **Trigger:** User activates the SOS via Button, Voice, or Shake.
2. **Locate:** App instantly fetches the most accurate live GPS location.
3. **Alert:** Dispatches an emergency SMS to all trusted contacts.
4. **Call:** Begins an auto-calling loop, dialing each contact sequentially.
5. **Connect:** The loop automatically halts as soon as a contact successfully answers.

---

## 🛠 Technologies Used

Built with modern Android development practices:
- **Language:** Kotlin
- **UI Toolkit:** Jetpack Compose
- **Location Services:** Google FusedLocationProvider
- **Concurrency:** Kotlin Coroutines
- **SDK:** Android SDK

---

## 🔐 Permissions Required

To function reliably in a crisis, SOS Rescue requires the following Android permissions:
- **Location** *(For live GPS tracking)*
- **Call Phone & Phone State** *(To manage the auto-dialer and detect answered calls)*
- **Send SMS** *(To dispatch the emergency alert texts)*
- **Microphone** *(For Voice SOS keyword detection)*

---

## 📌 Future Improvements

- ☁️ **Cloud Backup:** Secure syncing of SOS event history.
- 🚓 **Emergency Services:** Direct integration with local authorities (e.g., 100/911/112).
- 🧠 **AI Detection:** AI-based ambient danger and crash detection.

---

<div align="center">

### 👩‍💻 Developed By
**Sneha** *(Engineering Student)*

<br>

*📝 **License:** This project was developed for academic and educational purposes.*

</div>
