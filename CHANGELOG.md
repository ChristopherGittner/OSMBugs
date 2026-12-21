CHANGELOG
=========
V 2-0-0

New

- New design that follows the light or dark theme of the device
- The layers are now visible above the map and can be switched on and off there. Switching a layer on loads its errors. See GitHub issue #30
- New layer for elements with a fixme tag. See GitHub issue #44
- Osmose issues can be marked as fixed or as false positive. See GitHub issue #24
- Errors that are close to each other are grouped. If several are in the same place, a list lets you choose one
- The button of a layer shows 0 if nothing was found and a warning sign if loading has failed
- Elements can be opened in the web editor
- A long press on the map adds a note at that place
- The location permission is only requested when you use the location button
- New map styles: CyclOSM and Humanitarian. OpenSeaMap is now shown on top of the standard map
- You can log out of OpenStreetMap

Fixed

- Osmose errors are shown again. See GitHub issue #46
- The settings can be opened on devices with Android 15 and above. See GitHub issue #42
- The limit for the number of notes had no effect
- The Osmose level "Normal or Higher" did not include the high level
- Keepright errors of the type "missing tags" were never loaded
- Osmose issues of new types were left out
- A single note without comments, or an error that a server sent twice, made the whole layer fail
- A failed login was reported as successful
- A note disappeared from the map when a change to it failed
- An empty limit crashed the app

Changed

- Replaced Osmdroid, which is no longer maintained, with MapLibre. See GitHub issue #43
- Updated all libraries and removed those that are no longer needed
- Requires Android 7.0 or above
- Removed the map styles Public Transport, Base NL, Road NL and Fiets NL, and the lifetime override for map tiles


V 1-4-3

- Library updates


V 1-4-2

- Bugfix: Sharing of Locations not working on some devices
- Bugfix: Crash when restarting the App after setting an empty cache size / tile ttl


V 1-4-1

- Various Bugfixes. Thanks to the Users reporting and investigating the Errors
- Bugfix: Keepright Settings not accessible without Crash
- Bugfix: Crash when restarting the App after setting a max cache size / tile ttl
- Bugfix: Markers positions are slightly off
- Bugfix: OSM Notes can only be added when being logged in


V 1-4-0

- Switched to OAuth2 as login Method for OSM Notes
- Removed Mapdust support

V 1-3-6

- Downgrade Scribejava to 7.1.1 because of missing Dependency in recent Versions on older Android Versions

V 1-3-5

- Fixed a Null Pointer exception
- Reload Bugs from all Platforms, even if any of them Fails

V 1-3-4

- OSM Notes were not correctly reloaded when an error occurred during a transaction like commenting or closing a note

V 1-3-3

- Fixed login issue on Openstreetmap

V 1-3-2

- ViewBinding should be working now

V 1-3-1

- Build Fixes
- ViewBinding migration

V 1-3-0

- Rewrote the App in Kotlin

V 1-2-3

- Libraries Updated
- Bug Fixed: Using the Zoom Buttons while the map is following the GPS position lead to a crash

V 1-2-2

- Show a Message when adding a new Bug as a hint how to add new Bugs

V 1-2-1

- Enable Cleartext communication for http on Devices with Android 9 and above. See GitHub issue #22  

V 1-2-0

- Added an Option to set the maximum cache size of the tile cache. A 20 MB tolerance is set as a threshold 

V 1-1-6

- Increased the read Timeout for Osmose to 40 seconds, since some requests do take a long time to be processed
- Update AndroidAnnotations to 4.6.0

V 1-1-5

- Fixed a Bug: Mapnik tiles did not load, because the correct User-Agent was not set.
- Update Osmdroid to 6.1.0

V 1-1-4

- Fixed a translation Error

V 1-1-3

- Updated Android Annotations Library

V 1-1-2

- Fixed Bug: Calls to the Mapdust API with no results falsely showed the Message: "Failed to load from Mapdust"git 

V 1-1-1

- Tiles would not load if the default tile cache (external storage) was not writable. Changed the tile cache location to a internal folder.

V 1-1-0

- Added creation date to all Bug types

V 1-0-0

- Osm Notes is now the default Platformin the Bug list view
- Added a "Default Bug Platform" for new bug creation
- In the Bug List View, Osm Notes is now the default (first) tab
- Modified the behaviour of the Follow GPS option. (Activating it now centers on the last fix, and follows the GPS position until the map is moved)
- Bugs can now be added by long-clicking on the map
- Removed the Debug server option
- Removed the option to enable or disable the max zoom level override, since this is now handled by the osmdroid library

V 0-9-8

- Added an option to enable or disable the max zoom level override
- Added an option to clear the tile cache manually
- Fixed the floating action button icon on the main map

V 0-9-6

- Added changelog
- Increased maximum Zoom Level by 3
