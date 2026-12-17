# Live location link setup

The SOS app now sends one SMS link per SOS session. The foreground tracking service publishes each GPS fix to Firebase Realtime Database; the hosted page listens to the same session and moves the map marker. A Google Maps coordinate URL is only a snapshot, so it cannot provide this behavior by itself.

## Create and configure Firebase

1. Create a Firebase project and register an Android app with package `com.example.sosrescue`.
2. In **Authentication → Sign-in method**, enable **Anonymous**.
3. Create a **Realtime Database**. Copy its HTTPS database URL.
4. From Project settings, copy the Android app ID, Web API key, and project ID into a new root-level `firebase.properties` file (copy `firebase.properties.example`). Set `trackingBaseUrl` to the Firebase Hosting URL ending in `/track.html`.
5. In Firebase Console, open Realtime Database → Rules and publish the contents of `database.rules.json`. It allows read access to an unguessable session URL, while restricting writes to the anonymous account that created that session. Do not replace this with public write access.
6. Install/sign in to the Firebase CLI, select the project, then deploy the viewer page and database rules: `firebase use --add` followed by `firebase deploy --only hosting,database`.
7. Rebuild and install the Android app. During SOS, the first GPS fix creates the share link; subsequent fixes update that link. Stopping SOS deletes that session so the link no longer exposes its coordinates.

Without this Firebase setup the app keeps sending the SOS alert and, when available, one clearly labeled latest-location snapshot. It will not repeatedly text new coordinates.
