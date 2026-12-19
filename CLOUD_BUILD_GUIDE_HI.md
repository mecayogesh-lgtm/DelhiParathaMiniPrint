# Phone se APK online build karne ka tareeka (GitHub Actions)

1. GitHub par sign in karein (account na ho to banayein).
2. New repository banayein, naam `DelhiParathaMiniPrint` rakh sakte hain. Public ya Private dono chalega.
3. Is ZIP ke andar `DelhiParathaMiniPrint` folder ke **andar ke sabhi files/folders** repository ke root mein upload karein. `.github` folder bhi upload hona chahiye. GitHub website par folder upload ke liye desktop site mode ki zaroorat pad sakti hai; alternatively GitHub mobile app/web can upload files but nested `.github/workflows` path must be preserved.
4. Upload/commit ke baad repository ke **Actions** tab par jaayein. `Build Delhi Paratha Mini Print APK` workflow run hona chahiye. Agar workflow ko manually chalana ho: Actions → workflow → Run workflow.
5. Run complete hone par green check (success) aaye. Run ke page ke neeche **Artifacts** mein `DelhiParathaMiniPrint-debug-apk` download karein.
6. Artifact ZIP extract karein; andar `app-debug.apk` hoga. Phone par APK install karte waqt Android “Install unknown apps” permission maang sakta hai.

Agar run red/fail ho, Actions run ka error log/screenshot share karein.

Note: Ye debug APK hai. Abhi physical SC03h-DFBE printer ke saath print behavior validate nahi hua hai. Build successful hona hardware compatibility ka proof nahi hai.
