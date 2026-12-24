# Fire TV search and the Netflix clone (#420)

**Result: it doesn't work, and the clone can't fix it from its side.** Fire TV's
"Watch on Netflix" (Alexa, global search) keeps opening stock Netflix. Nothing here ships.
The patch code is in the tag `archive/feat/netflix-420-firetv-launch-target` (`de1369d`).

## What was tried

When the Fire TV launcher sends `com.amazon.device.REQUEST_CAPABILITIES`, Netflix's
`CapabilityRequestReceiver` replies with its launch target. Both `PLAY_INTENT_PACKAGE` and
`SIGNIN_INTENT_PACKAGE` come from one hardcoded string, `"com.netflix.ninja"`, so the clone
tells Fire TV to open stock. The opt-in patch "Fire TV: open search results in the clone"
replaced that string with `context.getPackageName()`. The method was checked statically on
13.0.1 25028, 13.2.2 27249 and 13.2.5 29005.

## What happened

Tested by forumaster on a Fire TV Stick 4K Max (1st gen, AFTKA, Fire OS 7.7.1.3), clone 13.0.1
25028 next to stock 13.2.5, on 2026-12-22:

- The clone did report its own package, and the launcher rejected all eight of its replies:
  `ComradeActionHandler: Encounter comrade broadcast with mismatch partner id: GVxxx => co…`.
  The masked package is 23 characters long, the length of `com.netflix.ninja.clone`. Stock's
  replies were accepted.
- Every Netflix record logged after a reboot still named `com.netflix.ninja`, and both
  "Watch on Netflix" attempts opened stock.

## Why

The launcher looks the package up in its own table of partners, and the clone isn't in it. In all
eight cases it logged this on the same thread just before the mismatch error (found by forumaster
in the same logs, posted on #420 on 2026-12-24):

```text
ProviderMetadataController: Comrade Intent package name is not found in table, provider id: GVxxx, packageName: coxxxxxxxxxxxxxxxxxxxxx
```

Stock's four logged replies passed without it. This confirms on Fire OS 7 what we had only inferred
from names in a public index of the Fire OS 8 launcher (`COMRADE_CHECK_PACKAGE_NAME`,
`validateProviderAndPackageName`).

It appears to check the package **named in** the reply, not the app that sent it. With the normal
1.72.5 clone, whose reply still names `com.netflix.ninja`, the launcher logged a Netflix `PLAY`
record within about a second of each of the clone's three broadcasts. That match is by timing only;
the broadcast contents weren't captured. So the clone can be accepted only by naming stock, and then
Fire TV opens stock.

Not known: how Fire TV fills the table, and what happens with stock disabled (it was enabled
throughout).

## What does work

- **The clone opens the right title when asked directly**, warm and cold:

  ```sh
  am start -n com.netflix.ninja.clone/com.netflix.ninja.MainActivity --es amzn_deeplink_data http://www.netflix.com/watch/<id>
  ```

- **Fire TV logs the title before it launches stock.** `AivConnector` wrote
  `Starting PreCache` with the exact `http://www.netflix.com/watch/<id>` URL 1.9 s and 3.8 s before
  the launch. An app with log access can therefore send the same title to the clone. That is the
  Home Redirect request,
  [Home-Redirect/firetv-home-redirect#15](https://github.com/Home-Redirect/firetv-home-redirect/issues/15).
  Reading the system log from inside the clone was ruled out, because it would give Netflix that
  access too.
