<p align="center">
  <img src="docs/logo.svg" width="120" alt="DocuMind logo">
</p>

<h1 align="center">DocuMind</h1>

<p align="center"><b>Search all your documents at once, have them read to you, and ask an AI on your phone about them. Fully offline.</b></p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-blue" alt="License: GPL-3.0"></a>
  <a href="#install"><img src="https://img.shields.io/badge/Platform-Android%2016%2B-3DDC84" alt="Platform: Android 16 or newer"></a>
  <a href="app/src/main/java/nl/documind/app"><img src="https://img.shields.io/badge/Language-Kotlin-7F52FF" alt="Language: Kotlin"></a>
  <a href="https://github.com/notoriouzz/DocuMind/releases/download/v1.4.0/DocuMind-v1.4.0.apk"><img src="https://img.shields.io/badge/Download-APK-2EE6C8" alt="Download the APK"></a>
</p>

<p align="center"><b>English</b> · <a href="README.nl.md">Nederlands</a></p>

---

You know you read it somewhere, but in which document? DocuMind reads the full text of everything you add, including scans and photographed letters, and searches all of it at once. This happens on your phone: the app has no internet permission.

## Features

**Finding**
- **Search all your documents.** Type one or more words and see which documents contain them, on which page and in which sentence. The beginning of a word is enough, and capitals and accents don't matter. Tap a result to open the page, with your words in yellow.
- **Search by meaning** (optional, 165 MB). [Smarter search](#add-the-ai-optional) also finds passages that say the same in other words or in another language.
- **Ask a question** (optional, 2.5 GB). The AI on your phone answers from your documents and gives the page number. Tap the source to open that page.

**Reading**
- **Many file types.** PDF, Word, OpenDocument, RTF, plain text, Markdown, HTML, e-books (epub) and photos. Open or share them to DocuMind from your mail or browser. PDFs with a password work too: DocuMind asks for it and then keeps its own copy **without a password** on your phone. If you share the document from the app, that copy is sent. Your original file does not change.
- **Paper and scans.** Photograph a letter, crop it and have it read to you. The app also recognises the text on scanned pages (OCR) in English, Dutch, German, French and Spanish.
- **Read aloud.** Built-in English and Dutch voices read to you and highlight the word you hear. Reading continues with the screen off, skips page headers and footers, and has a sleep timer. Tap a sentence to continue from there, or carry on with one tap from the start screen. It also reads summaries and AI answers, and you can correct how a word is pronounced.
- **Table of contents.** Jump straight to a chapter, section or article.
- **Comfortable reading.** White, beige or night pages, or just the text in your own font size, which you can also select and copy. The app has a light and a dark theme.
- **Notes and organising.** Bookmarks, notes, coloured words, folders, tags and favourites.

**Asking the AI** (needs the AI download)
- **About one document or all of them.** The AI answers from the few passages that fit your question best. Want to see everything about a subject? Then use search.
- **About one page.** The AI also looks at tables, figures and photos. It sometimes misses things in large tables.
- **In your language.** You get the answer in the language of your question, even if the document is in another language. If you ask about all your documents at once, this needs Smarter search.
- **With your voice.** Speak your question and check it before you send it.

**Studying**
- **Summaries** (needs the AI download) of a short document with one tap, or of the chapters or pages you choose, in the language of the document. Ask your follow-up questions right below the summary.
- **Flashcards** you write yourself, or taken from questions and answers already in your document. The app decides when you see a card again.
- **Quiz** with multiple-choice questions about your flashcards.
- **Quizlet.** Copy flashcards to and from Quizlet as text.

An AI can make mistakes, and it is better in some languages than in others. Check important answers in the document itself.

**Languages.** The app is in English and Dutch and follows your phone; you can also choose under Settings → Language. For reading aloud in other languages, DocuMind uses a voice on your phone that works offline, if there is one. Under Settings → Voices you can listen to the offline voices on your phone and choose one for each language, also for English and Dutch.

## Screenshots

| Documents | Search | Read aloud | Ask | Summary |
|---|---|---|---|---|
| <img src="screenshots/documents-en.png" width="140" alt="Documents"> | <img src="screenshots/search-en.png" width="140" alt="Search"> | <img src="screenshots/read-aloud-en.png" width="140" alt="Read aloud"> | <img src="screenshots/ask-en.png" width="140" alt="Ask"> | <img src="screenshots/summary-en.png" width="140" alt="Summary"> |

The books in the screenshots are *Calculus Made Easy* by Silvanus P. Thompson, from [Project Gutenberg](https://www.gutenberg.org/ebooks/33283), and *Alice in Wonderland* by Lewis Carroll.

## Install

**You need:** a phone with Android 16 or newer and a 64-bit ARM processor. For the AI, 8 GB of RAM is recommended. DocuMind is tested on a Galaxy S22+ with Android 17 (LineageOS).

### Option 1: directly on your phone (recommended)

1. On your phone, tap **Download** at the top of this page. You can also open the [latest release](https://github.com/notoriouzz/DocuMind/releases/latest) and choose **DocuMind-v1.4.0.apk**.
2. Open the file. If Android asks whether to allow apps from this source, allow it once. If Google Play Protect warns about an unknown app, tap **More details → Install anyway**. You see this because the app doesn't come from the Play Store.
3. Open **DocuMind** and tap **+** to add your first document.

### Option 2: from a computer

Turn on USB debugging on your phone, connect it and install the downloaded APK with [adb](https://developer.android.com/tools/adb):

```powershell
adb install -r DocuMind-v1.4.0.apk
```

### Option 3: build it yourself

You need Windows and [Android Studio](https://developer.android.com/studio). Download this repository, connect your phone and run this in PowerShell, in the project folder:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
powershell -ExecutionPolicy Bypass -File scripts\haal-stem.ps1
.\gradlew.bat installRelease
```

The first script downloads the Dutch and English voices (21 MB each). An app you build yourself has a different signature from the download, so you can't install one over the other.

### Add the AI (optional)

Reading, searching and read aloud work right away. You add the free AI once, without an account:

1. In DocuMind, open **Settings** and tap **Add the AI**.
2. Tap **Download**. Your browser downloads the right file (2.5 GB, so use Wi-Fi).
3. Go back to DocuMind, tap **Choose a file** and pick the download. The name may be a string of letters and numbers.
4. Tap **Delete download** to free up the space again.

Do the same with **Smarter search** (165 MB) to also find text that says the same in other words or another language. Keep about 6 GB of storage free while adding the AI.

The files are [Gemma 4 E2B](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm) and [EmbeddingGemma 2 Text 270M](https://huggingface.co/litert-community/embeddinggemma-2-text-270m-litert-lm), both Apache-2.0. The app links to the exact versions it was tested with.

### Updating

DocuMind can't check for updates itself, because it has no internet access. Tap **Settings → Check for updates** to open the [latest release](https://github.com/notoriouzz/DocuMind/releases/latest) in your browser and compare it with your version. Then download the new version and install it over the old one. Your data stays. Don't remove the old app first: that deletes your documents in DocuMind.

## Privacy

- No account, no ads, no tracking. The app has no internet permission, so it can't send anything by itself.
- Sharing only happens when you tap share.
- The microphone only turns on when you tap it. The recording is not kept.
- DocuMind is not part of Android's backup. If you remove the app or switch phones, you lose the documents, cards and notes in DocuMind. Keep your original files yourself.

## Support and contributing

Enjoying the app? You can buy me a coffee on [Ko-fi](https://ko-fi.com/tartaruzz). Something not working? Open an issue in this repository. Want to help build it? Read [CONTRIBUTING.md](CONTRIBUTING.md).

## License

© 2026 Tartaruzz. DocuMind is open source under the [GNU General Public License v3.0](LICENSE). You may use, change and share the app. If you share a changed version, it must also be under the GPL-3.0, with its source code. The components used are listed in [docs/LICENTIES.md](docs/LICENTIES.md) and in the app under **Settings → Open-source components**.
