# Director Cam (Fabric 1.20.1)

TV-style camera tools for Minecraft, with its own recorder and replay editor.

## Keys (change them in Options > Controls > Director Cam)
| Key | What it does |
|---|---|
| K | Open / close the Director screen |
| F6 | Start / stop recording |
| O, arrows | Editor: play/pause, seek, speed |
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

## Record & Edit (no Replay Mod needed)
1. Press **F6** to start recording, play out your entrance, press **F6** again. Recordings are saved in
   `.minecraft/directorcam/recordings`.
2. Later, in the same world: **K > Record & Edit > Open**. Ghost copies of everyone and everything replay in the world.
   Use spectator mode to fly around freely.
3. Editor keys: **O** play/pause, **Left/Right** jump 1s (Shift = 5s), **Up/Down** speed. Click the timeline bar
   in the screen to jump anywhere.
4. Pause where you want a camera change and add it: cut to a shot, start a move, crash zoom, or back to free camera.
   With "Camera track" ON, playback follows your camera events. Turn it off to fly around freely while you plan.
5. To make a video, hide the HUD (F1) and capture the playback with Windows' built-in Game Bar (Win + Alt + R).

Recorded: players (with skins while they're online), mobs, items, held items and armour, arm swings, sounds
and Pyro Mines bursts (Pyro Mines 1.2.0 or newer). Not recorded: block changes, so the replay uses the world
as it is now. Paintings, item frames, armour stands and display blocks are left as part of the live world.
