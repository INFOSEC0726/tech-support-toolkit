# Google Play in-app updates

This build uses the official AppUpdateManager library (2.1.0). It checks at launch and on resume with a five-minute automatic throttle. Manual checks are available in Settings and About. A Play update must be newer than the installed version. Flexible updates are the default. Only Play-allowed immediate updates with priority 5, or priority 4 with at least seven days of staleness, are offered as immediate. Interrupted immediate updates resume when Google Play reports them in progress.

The flexible flow displays Google Play's actual byte counters, reports downloaded updates and offers restart and installation. Offline tools have no dependency on update availability. A sideload or an unavailable Play service can display an unavailable state. The store link opens only on user action.

| Case | Verification |
| --- | --- |
| Flexible eligible | JVM test passed for type selection |
| Immediate eligible | JVM tests passed for priority, staleness and Play eligibility |
| No update available | Handling implemented. Needs Play-delivered fixture |
| Flexible download, interruption and restart/install | Handling implemented. Needs Play-delivered fixture |
| Immediate approval, cancellation and resumption | Handling implemented. Needs Play-delivered fixture |
| Data preservation across a Play update | Needs Play-delivered update and pre-upgrade fixture |

A signed build on a Play Internal Testing track or Internal App Sharing with the same package and a higher version code is needed for end-to-end delivery verification. No Play account, eligible app listing, or authorized test release was supplied in this workspace.

[Official Kotlin and Java integration guide](https://developer.android.com/guide/playcore/in-app-updates/kotlin-java)
[Official Play in-app update testing guide](https://developer.android.com/guide/playcore/in-app-updates/test)

The sideloaded debug build showed the unavailable state in About while airplane mode was on and Wi-Fi was off. The local tool UI remained usable. The Android fixture suite also passed under these conditions.
