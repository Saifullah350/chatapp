# Still Chat

Still Chat is a native Android app for the Sukkur IBA University BSCS-VII Firebase Chat lab. It uses Kotlin, Firebase Authentication, Cloud Firestore and Android RecyclerView.

| Screen | Features |
| --- | --- |
| Login | Email, password and a Register link. Firebase restores a signed-in session. |
| Register | Full name, email, password and confirmation. Input errors appear as Toasts. |
| Conversations | Other registered users, last-message previews, timestamps and Logout. Tap a person to open Chat. |
| Chat | Live one-to-one text messages. Sent messages are on the right, received messages are on the left. |

## 1. Open the complete project

1. Extract `FirebaseChatLab-Kotlin.zip` in Windows.
2. Open Android Studio and choose **File → Open**. Select the extracted `FirebaseChatLab` folder that contains `settings.gradle.kts`. Click **Trust Project** if prompted.
3. If Android Studio requests SDK 35, install **Android SDK Platform 35** and **Android SDK Platform-Tools** in **Tools → SDK Manager**.
4. If Gradle reports a Java toolchain error, open **File → Settings → Build, Execution, Deployment → Build Tools → Gradle**, then choose or download a JDK 17 under **Gradle JDK**.

## 2. Connect Firebase

1. Open the [Firebase console](https://console.firebase.google.com/) and create a project. Google Analytics is optional for this project.
2. On **Project overview**, select the Android icon to add an Android app. Enter the package name **`com.example.firebasechat`**. App nickname is optional.
3. Download `google-services.json`. In Windows File Explorer, paste it inside `FirebaseChatLab/app/`, alongside `build.gradle.kts`. The project already contains the Gradle plugin and Firebase dependencies.
4. In Firebase, open **Authentication → Get started → Sign-in method**. Select **Email/Password**, enable the Email/Password toggle and click **Save**.
5. Open **Firestore Database → Create database**. Create the default Firestore database in production mode. In its **Rules** tab, replace the starter rules with the full contents of this project's `firestore.rules`, then click **Publish**.
6. Return to Android Studio and click **File → Sync Project with Gradle Files**.

If you already registered `com.example.firebasechat` in a Firebase project for this lab, you can reuse its `google-services.json`. Publish the rules from this ZIP for the new version. Accounts from the earlier prototype may be prompted to complete their profile once.

## 3. Connect your vivo phone by USB

1. Unlock the phone. Search its Settings for **Build number** or **Software version**. Tap the build entry seven times to enable Developer options.
2. Search Settings for **Developer options**. Turn on **USB debugging**.
3. Plug the phone into your laptop with a USB cable that transfers data. On the phone, choose **File transfer** if prompted and tap **Allow** on **Allow USB debugging?**.
4. In Android Studio, select your phone in the top device dropdown. Keep **app** as the run configuration and click the green **Run ▶** button.
5. If the dropdown still shows **No Devices**, reconnect with the phone unlocked and try a different data cable or port. Run this from Android Studio's PowerShell terminal if your SDK is in the default Windows location:

   ```powershell
   & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices
   ```

   If it says `unauthorized`, approve the USB debugging prompt on the phone. If the list is empty, use **Tools → Troubleshoot Device Connections**, check Platform-Tools in SDK Manager and check Windows Device Manager for an ADB driver issue. If you installed the SDK somewhere else, get its actual location from Android Studio's SDK Manager and use that path.

## 4. Test the four screens

1. Tap **Create an account**. Try mismatched passwords. A Toast should explain the error.
2. Register with a valid full name, email and matching password. You should arrive on **Conversations**.
3. Register a second account with a different email. On one phone, you can log out and switch accounts to verify delivery and saved previews. Use two phones signed in to different accounts to verify that both screens update live.
4. Send a message from each account. Check the bubble sides, last-message preview, and logout and login.
5. In Firebase's Firestore Data tab, check that each `users` document has `uid`, `name` and `email`. Check that message documents under `inboxes/{firstUid}/peers/{secondUid}/messages` have `senderId`, `text` and `timestamp`.

## 5. Submit on GitHub

1. Create an empty GitHub repository. If it is private, make sure your instructor can access it.
2. In Android Studio's Terminal, run the commands below from the `FirebaseChatLab` folder. Replace the URL with your repository URL. If Git asks for your author details, set your own name and email and repeat the commit.

   ```powershell
   git init -b main
   git add .
   git status --short
   git ls-files -- ':(glob)**/google-services.json'
   git commit -m "Build Kotlin Firebase chat lab"
   git remote add origin https://github.com/YOUR-USERNAME/YOUR-REPOSITORY.git
   git push -u origin main
   ```

   The `git ls-files` check should print nothing. The included `.gitignore` excludes `google-services.json`. Verify it is also absent from the repository on GitHub.

3. Replace `StudentID` with your own ID. Email only your repository URL in the message body.

   **To** shahzaibhassan@iba-suk.edu.pk  
   **Subject** BSCS-VII Lab Task: Firebase Chat App - StudentID

## Firestore layout

- `users/{uid}` stores the required UID, name and email. The user can read their own record.
- `directory/{uid}` contains the display name so signed-in users can find each other without exposing emails.
- `chatPreviews/{pair}` stores the latest message for the two members. The app writes the new message and its preview together in a batch.
- `inboxes/{firstUid}/peers/{secondUid}/messages` stores individual messages. The app displays the latest 100 in chronological order. Read access is restricted to the two participants.

[Firebase Android setup](https://firebase.google.com/docs/android/setup) · [Run Android apps on a physical phone](https://developer.android.com/studio/run/device)
