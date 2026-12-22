# Haze

A standalone Norns / ShieldXL sketch inspired by jabeau_'s filtered-noise
resampling patch. It operates on the line input, not a built-in noise source.

**Line input → ten narrow bands at 110, 220, …, 1100 Hz → phase-offset LFO gain + upper-band drift → 8-second mono capture → pitched playback from a
random start point per note.**

The parallel band-pass bank isolates a tone from broadband sound; the
screenshot calls these “notches,” but a literal notch removes a band. The
first two filters stay at 110 and 220 Hz. Breathe changes the gain of all
bands and detunes only the upper eight. At full depth that is ±3 dB on
the anchors, ±9 dB above them, and up to ±32 cents on the highest band.
At zero depth all bands stay at exact harmonic centers with steady gain.
Periodic shapes are offset across bands, not a master volume tremolo. Playback changes both pitch and speed, like Simpler
with warping off. There is no pitch detector, time stretch, or global insert.

## Install

1. Unzip the download. Copy the **haze** folder into **dust/code**
   on the Shield, including its **lib** subfolder. A USB MIDI keyboard is
   optional.
2. Restart Norns to load the new SuperCollider class, then choose
   **SELECT → haze**. If the engine fails to load, check Maiden's
   SuperCollider log. No custom UGens or firmware changes are required by
   the draft.
3. In **LEVELS**, leave **INPUT** and **ENGINE** up, put **MONITOR** at
   minimum for wet-only listening, and start with a low **OUTPUT** level.
   Feed line-level audio into Left In. A line-level recording of a room
   or a quiet noisy synth makes a better first test than an unplugged
   input. Increase **Lift** gradually if the source is quiet.

## Play

- **E1 Lift**: input gain, 0–42 dB. **E2 Focus**: higher Q isolates more
  narrowly. **E3 Breathe**: combined gain / upper-harmonic drift depth.
  **Breathe wave** in PARAMETERS selects Sine, Triangle, Ramp, Square, or
  Noise (smoothed random, not audible white noise). **Breathe rate** is in
  hundredths of a hertz: 19 = 0.19 Hz (a little over five seconds per cycle).
  Ramp and Square edges are smoothed. Once captured, the movement is baked
  into the sample; change Breathe and capture again to hear a new setting.
- **K2 Grab**: records eight seconds of the already-filtered input.
  It replaces the current in-memory capture and then turns off the
  script's live audition so you can hear only the sampler.
- **K3 Preview**: plays A2 from a new random position. Use this even if
  you don't have a keyboard connected.
- **PARAMETERS**: choose Left, Right, or L+R mono; set Output and Hear live
  filter; select your Norns MIDI virtual port and channel. Play A0–A4
  chromatically (A2 is the original speed). Up to eight note slots.
- **MIDI arp** cycles held notes up in eighths at the Norns clock tempo.
  The arp is off by default. When enabled, hold a chord; every trigger
  picks a new start point. Release and replay held notes after toggling
  the arp or re-capturing. Notes are short one-shots, not sustained loops.
- The capture is temporary and does not survive switching scripts or
  rebooting. Use the Norns **Tape** recorder to save the performance as a
  WAV, then load that WAV into MLRe. Keep the Norns dry monitor down if
  you want just the patch in the recording.

## First listening test

Feed broadband audio and listen for a steady A whose texture shifts.
Capture it, stop the incoming sound, and press K3 repeatedly: each note
should start at a different point. Play A2 then A3: A3 should be an octave up
and read the original material twice as fast. Then turn on the arp and
hold a chord.

Lua control flow tested with a mocked Norns runtime; SuperCollider audio
and the physical ShieldXL have not been tested.

References: [stock Norns audio input engine](https://github.com/monome/norns/blob/main/sc/engines/Engine_SimplePassThru.sc)
and [SuperCollider RecordBuf](https://doc.sccode.org/Classes/RecordBuf.html).
