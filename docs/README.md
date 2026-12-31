# CompanyOS Web (GitHub Pages)

This `/docs` folder is a zero-build static web app version of **CompanyOS** designed to deploy directly to **GitHub Pages** and share the exact same **Firebase Free Spark Tier** Firestore database and security rules as the Android app.

## Deploy on GitHub Pages (Free)

1. Push this repository to GitHub.
2. Open your repo **Settings -> Pages**.
3. Under **Build and deployment**, choose **Deploy from a branch**, select your default branch (`main`) and folder **`/docs`**, then click **Save**.
4. Your site will go live at `https://<your-username>.github.io/<repo-name>/`.

## Connect Firebase Web Auth & Firestore (One-Time)

1. In the [Firebase Console](https://console.firebase.google.com/), open project **`gen-lang-client-0531487239`**.
2. Go to **Project Settings -> Your apps -> Add app -> Web (`</>`)** and copy the `firebaseConfig` snippet.
3. Go to **Authentication -> Settings -> Authorized domains** and add your GitHub Pages domain (e.g. `<your-username>.github.io`).
4. Open `docs/firebase-config.js` on GitHub, replace the `PASTE_...` placeholders inside `PUBLIC_FIREBASE_WEB_CONFIG` with your copied Web `firebaseConfig` values, and commit the change. Once committed, **everyone** goes straight to **Continue with Google** (no setup screen).
   - *(Alternatively, leave the placeholders as-is and paste the snippet once per browser on the setup screen.)*
5. Database ID is pre-set to `ai-studio-android-companyo-58c3727e-a956-4608-8787-d9be958d4460` so Web and Android share identical live company data.
