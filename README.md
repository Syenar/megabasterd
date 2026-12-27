# MegaBasterd — Syenar fork

**MegaBasterd was originally created by [Tonikelope](https://github.com/tonikelope). This unofficial fork is maintained by Syenar.** It keeps MegaBasterd’s cross-platform MEGA download, upload, and streaming features, with a quality-of-life improvement for people who open Settings often.

[Download the latest Syenar fork release](https://github.com/Syenar/megabasterd/releases/latest) · [Browse all releases](https://github.com/Syenar/megabasterd/releases) · [View the original Tonikelope project](https://github.com/tonikelope/megabasterd)

![MegaBasterd 8.67 (Syenar fork) on Windows with New (+) between Uploads and COPY LINKS and the Settings cog beside DEBUG LOG](megabasterd-syenar-8.67-windows.jpg)

Choose **New (+)** to add a download from the former START position. The **Settings** cog beside **DEBUG LOG** opens preferences in one click.

## What this fork adds

- **Direct main-page actions.** The **New** tab (+) opens the New download flow, and `COPY LINKS` opens the existing copy-links action. Both are one click away in the main tab strip. The Uploads pane has its own New upload button.
- **Link Grabber.** Each MEGA link has an availability indicator beside its line. The download confirmation button uses dark navy text on light blue.
- **Keyboard shortcuts.** Press Enter to submit download links, or Shift+Enter to add another line. Enter also activates the primary confirmation buttons.
- **Folder cache settings.** Choose when to reuse a saved folder listing and whether to save fresh listings. [See the two settings](#folder-cache-settings).
- **Quick Settings access.** A gear button beside DEBUG opens the existing Settings dialog directly, with the normal save and account cleanup behavior. Opening or closing it keeps your selected Downloads, Uploads, or DEBUG page in view.
- **Accessible, resizable control.** The gear has a translated Settings tooltip and accessible name, responds to keyboard focus, shows hover feedback, and scales with the app’s zoom setting.
- **In-app Windows updates.** The installed Windows app checks the Syenar fork at startup and from Help > About. Choose **Install update** to download the installer, verify its SHA-256, save the transfer queue, and reopen the app in the same installation folder. Standalone JAR users can open the fork release page from About.
- **Clear fork identity.** The app window, tray tooltip, and About dialog identify the Syenar fork and credit Tonikelope as the original creator.

The **New** and `COPY LINKS` tabs are Syenar fork additions to the main page. The current upstream application also has separate New download and New upload buttons, auto-accept folder links, optional automatic public links for uploads, and the KEEP THIS action for folder contents. The Syenar fork adds the Settings gear, fork-specific update links and release checks, and clear in-app credit for Tonikelope with Syenar identified as the maintainer.

## Folder cache settings

Open the **Settings** gear beside **DEBUG LOG**, then select **Downloads**. Both options apply to the list of files inside a MEGA folder.

![Two unchecked boxes in the installed Syenar 8.67 Windows app: Ask before using cached folder data and Automatically cache folder data](folder-cache-settings-8.67.png)

| Setting | On | Off |
| --- | --- | --- |
| **Ask before using cached folder data** | When a saved listing exists, choose whether to use it or fetch a fresh one. | Always fetch a fresh listing without asking. |
| **Automatically cache folder data** | Save each fresh listing for later reuse. | Skip creating or refreshing saved listings. |

For fresh listings every time, with no popup and no automatic saving, leave **both boxes unchecked** as shown. Select **Save** after changing either setting.

## Download and run

On 64-bit Windows, download **MegaBasterd-Syenar-8.71-Windows-x64-Setup.exe** from the [latest release](https://github.com/Syenar/megabasterd/releases/latest). Close MegaBasterd before installing.

For the cross-platform Java build, download `MegaBasterd-8.71-jar-with-dependencies.jar` from the [latest release](https://github.com/Syenar/megabasterd/releases/latest). It includes its Java dependencies and runs with Java 8 or later:

```text
java -jar MegaBasterd-8.71-jar-with-dependencies.jar
```

The release includes a SHA-256 checksum. Source code for each release is available in its tag and GitHub source archives.

## Original project and license

MegaBasterd was created by [Tonikelope](https://github.com/tonikelope), who remains credited in the application and source. This repository is an independent community fork maintained by **Syenar**. It is not an official upstream release. Visit the [original project](https://github.com/tonikelope/megabasterd) for upstream development and releases.

This fork preserves the upstream copyright notices and is distributed under the [GNU General Public License v3](LICENSE). MegaBasterd must be used in accordance with [MEGA’s terms of use](https://mega.io/terms).

## Search terms

MegaBasterd Syenar fork, Tonikelope MegaBasterd fork, MEGA downloader for Windows Linux macOS, MEGA download manager, MEGA uploader, MEGA streaming, quick settings shortcut, open-source MEGA client.

---

<h1>MegaBasterd</h1>

[![Maintenance](https://img.shields.io/badge/Maintained%3F-yes-green.svg)](https://GitHub.com/Naereen/StrapDown.js/graphs/commit-activity) [![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)

<p align="center"><i>"If it compiles, it's good; if it boots up, it's perfect." (Linus Torvalds)</i></p>
<p align="center"><a href="https://github.com/Syenar/megabasterd/releases/latest" target="_blank"><img src="https://raw.githubusercontent.com/tonikelope/megabasterd/master/src/main/resources/images/mbasterd_logo_git.png"></a></p>
<h2 align="center"><a href="https://github.com/Syenar/megabasterd/releases/latest" target="_blank"><b>Download latest build</b></a></h2>
<h3 align="center"><i>Note: MegaBasterd jar version requires <a href="https://adoptium.net/es/temurin/releases/?version=11" target="_blank">Java 8 or later</a>.</i></h3>
<p align="center"><a href="https://github.com/Syenar/megabasterd/releases/latest" target="_blank"><img src="https://raw.githubusercontent.com/tonikelope/megabasterd/master/src/main/resources/images/linux-mac-windows.png"></a></p>
<p align="center"><a href="https://github.com/tonikelope/megabasterd/issues/397"><b>Would you like to help by translating MegaBasterd into your favorite language?</b></a></p>


![MegaBasterd 8.67 Syenar fork on Windows](megabasterd-syenar-8.67-windows.jpg)




<p align="center"><a href="https://youtu.be/5TkBXT7osQI"><b>MegaBasterd DEMO</b></a></p>

<p align="center"><img src="https://raw.githubusercontent.com/tonikelope/megabasterd/master/coffee.png"><br><img src="https://raw.githubusercontent.com/tonikelope/megabasterd/master/src/main/resources/images/ethereum_toni.png"></p>

<p align="center"><a href="https://github.com/tonikelope/megabasterd/issues/385#issuecomment-1019215670">BONUS: Why the f*ck has MegaBasterd stopped downloading?</a></p>

<p align="center"><b>IMPORTANT:</b> You are not authorized to use MegaBasterd in any way that violates <a href="https://mega.io/es/terms"><b>MEGA's terms of use</b></a>.</p>


## Updates

About now has one **Check for updates** button. When a newer Syenar release is available, it offers the in-app installation immediately.
