# Director Cam (Fabric 1.20.1)

TV-style camera tools for Minecraft. Works live, and inside Replay Mod replays.

## Keys (change them in Options > Controls > Director Cam)
| Key | What it does |
|---|---|
| K | Open the Director screen |
| Numpad 1-9 | Cut to shot 1-9 |
| Numpad 0 | Back to your own view (stops shots and moves) |
| Numpad Enter | Play the selected move |
| Numpad . | Add the current view as a keyframe to the selected move |
| Numpad + / - (hold) | Zoom in / out |
| [ and ] (hold) | Roll the camera left / right |
| \ | Reset zoom and roll |
| Numpad / | Crash zoom |
| Numpad * | Handheld shake on/off |
| (unbound) | Play move 1-9 |

## Shots
Fly to a spot (spectator or creative flight), open the Director screen (K) > Shots, and press Save view.
Cut to it with its numpad key. Set "Shot change: glide time" on the Effects tab for smooth moves between shots.

## Moves
Moves tab: pick a move, fly to each camera spot and press "Add current view" (or Numpad . without opening the screen).
Each keyframe gets a time (seconds), FOV and roll you can edit. Options: smooth curve or straight path,
dolly zoom (the subject stays the same size while the background stretches), and what happens at the end.
Tip for a dolly zoom: make 2 keyframes looking at the same subject, one close and one far away, and turn Dolly zoom ON.

## Replay Mod
Open a replay, go to the moment you want, and press a move's key (or the crash zoom key).
The move is pinned to that point in the replay: it plays whenever the replay passes that time,
including when you render a video. Press Numpad 0 to remove it.
Shots, live zoom, roll and shake also work in replays but are not pinned to the timeline.
