# Simple AdBlock (Android)

A tiny, no-root ad blocker for Android phones (made for a Galaxy S25+).
It blocks ad and tracker domains **system-wide, in every app**, using the
[StevenBlack hosts list](https://github.com/StevenBlack/hosts) (~80,000 domains).

## How it works
The app starts a local "VPN" that only captures DNS lookups. When an app asks for an
ad server (e.g. `doubleclick.net`), the app answers "doesn't exist", so the ad never
loads. All other lookups are forwarded to Cloudflare (1.1.1.1) / Google (8.8.8.8) DNS.
Your normal traffic never passes through the app, so speed and battery are unaffected.
Nothing is logged or sent anywhere.

## Auto-close pop-up ads (games)
Some games still show full-screen ads (when the ad is cached or comes from an allowed server).
The **auto-close** feature watches for screens that belong to ad networks (AdMob, AppLovin,
Unity Ads, ironSource, Vungle, Meta, Mintegral, Pangle, Chartboost, …). As soon as one
appears, it taps the ad's Close/Skip button, or presses Back, until you're back in your game.
If the ad opens the Play Store by itself, it goes back to the game too.

Turn it on: app › **Set up auto-close ads** › Installed apps › Simple AdBlock › On.
If Samsung shows **"Restricted setting"**: Settings › Apps › Simple AdBlock › ⋮ ›
**Allow restricted settings**, then try again.

## Reward ads (revives, extra lives, coins)
Reward ads only pay out when you actually watch them, so there are two ways to keep them:
- **Games where ads are allowed:** in the app, tick games like Block Blast. Ads in those
  games are neither blocked nor auto-closed, so revive ads load and pay out. Every other
  app stays ad-blocked.
- **Quick Settings tile "Ad blocking":** swipe down twice › ✎ (edit) › drag *Ad blocking*
  into your tiles. One tap pauses all blocking (DNS + auto-close) and another tap turns it
  back on. Give it a couple of seconds after resuming before ads are blocked again. Some ads won't let anything close them until their countdown ends; those
are closed the moment the countdown finishes.

## Getting the APK
On your phone, open this link and the APK downloads directly (no GitHub account needed):

https://github.com/ofrishayleeyair-ops/Claude-code3/releases/download/adblocker-latest/SimpleAdBlock.apk

Then tap the download, allow "Install unknown apps" for your browser when asked, and tap Install.

## Setup on the S25+
1. Open Simple AdBlock → **Turn on** → accept the VPN prompt.
2. Settings › Connections › More connection settings › **Private DNS → Off**.
3. Same screen › **VPN** › ⚙ Simple AdBlock › enable **Always-on VPN** (survives reboots).
4. Settings › Apps › Simple AdBlock › Battery › **Unrestricted**.
5. In Chrome / Samsung Internet, turn off "Use secure DNS".

## Limits (true of every non-root blocker)
- Ads served from the same servers as the content — **YouTube, Instagram, Facebook,
  TikTok feed ads** — cannot be blocked by DNS.
- Only one VPN can run at a time, so it can't be combined with another VPN app.
- If an app breaks, it's usually because a domain it needs is on the list.
