-- haze
-- turn incoming sound into a playable
-- A2-tuned sample.
--
-- K2 : grab 8 seconds
-- K3 : preview at A2
-- E1/E2/E3 : lift / focus / breathe
-- PARAMETERS : input, level, live, arp, MIDI

engine.name = "Haze"

local capture, arp_clock, midi_in
local recording, ready = false, false
local held, slots = {}, {}
local cursor, arp_step = 0, 0
local root = 45

local function play(note, vel, owner)
  if not ready or recording then return end
  local slot = cursor
  cursor = (cursor + 1) % 8
  slots[slot] = owner
  engine.play(slot, note, vel)
end

local function release(note)
  for slot, owner in pairs(slots) do
    if owner == note then
      engine.stop(slot)
      slots[slot] = nil
    end
  end
end

local function reset_notes()
  for slot = 0, 7 do engine.stop(slot) end
  held, slots, arp_step = {}, {}, 0
end

local function set_port(port)
  if midi_in then midi_in.event = nil end
  reset_notes()
  midi_in = midi.connect(port)
  midi_in.event = function(data)
    local m = midi.to_msg(data)
    local channel = params:get("hh_channel") - 1
    if channel ~= 0 and m.ch ~= channel then return end
    if m.type == "note_on" and m.vel > 0 then
      if recording or not ready then return end
      -- Keep pitch tracking exact within the four-octave performance range.
      if m.note < 21 or m.note > 69 then return end
      held[m.note] = m.vel / 127
      if params:get("hh_arp") == 1 then
        release(m.note)
        play(m.note, held[m.note], m.note)
      end
    elseif m.type == "note_off" or (m.type == "note_on" and m.vel == 0) then
      held[m.note] = nil
      release(m.note)
    end
  end
end

local function arp()
  while true do
    clock.sync(0.5)
    if ready and not recording and params:get("hh_arp") == 2 then
      local chord = {}
      for note in pairs(held) do chord[#chord + 1] = note end
      table.sort(chord)
      if #chord > 0 then
        arp_step = (arp_step % #chord) + 1
        local note = chord[arp_step]
        play(note, held[note])
      else
        arp_step = 0
      end
    end
  end
end

function init()
  params:add_option("hh_source", "Input", {"Left", "Right", "L+R mono"}, 1)
  params:set_action("hh_source", function(x) engine.source(x - 1) end)
  params:add_number("hh_gain", "Input lift (dB)", 0, 42, 18)
  params:set_action("hh_gain", engine.gain)
  params:add_number("hh_focus", "Harmonic focus (Q)", 10, 95, 35)
  params:set_action("hh_focus", engine.focus)
  params:add_number("hh_motion", "Breathe depth (%)", 0, 100, 45)
  params:set_action("hh_motion", function(x) engine.motion(x / 100) end)
  params:add_option("hh_breath_wave", "Breathe wave", {"Sine", "Triangle", "Ramp", "Square", "Noise"}, 1)
  params:set_action("hh_breath_wave", function(x) engine.breathWave(x - 1) end)
  params:add_number("hh_breath_rate", "Breathe rate (centiHz)", 2, 400, 19)
  params:set_action("hh_breath_rate", function(x) engine.breathRate(x / 100) end)
  params:add_number("hh_level", "Output (%)", 0, 100, 40)
  params:set_action("hh_level", function(x) engine.level(x / 100) end)
  params:add_option("hh_live", "Hear live filter", {"Off", "On"}, 2)
  params:set_action("hh_live", function(x) engine.live(x - 1); redraw() end)
  params:add_option("hh_arp", "MIDI arp (eighths)", {"Off", "On"}, 1)
  params:set_action("hh_arp", function() reset_notes(); redraw() end)
  local ports = {}
  for i = 1, #midi.vports do ports[i] = tostring(i) end
  params:add_option("hh_port", "MIDI virtual port", ports, 1)
  params:set_action("hh_port", set_port)
  local channels = {"Omni"}
  for i = 1, 16 do channels[#channels + 1] = tostring(i) end
  params:add_option("hh_channel", "MIDI channel", channels, 1)
  params:set_action("hh_channel", reset_notes)
  params:bang()
  arp_clock = clock.run(arp)
  redraw()
end

function enc(n, d)
  local id = ({"hh_gain", "hh_focus", "hh_motion"})[n]
  if id then params:delta(id, d); redraw() end
end

function key(n, z)
  if z ~= 1 then return end
  if n == 2 and not recording then
    reset_notes()
    recording, ready = true, false
    params:set("hh_live", 2)
    engine.grab(1)
    capture = clock.run(function()
      clock.sleep(8.25)
      recording, ready, capture = false, true, nil
      params:set("hh_live", 1)
      redraw()
    end)
    redraw()
  elseif n == 3 then
    play(root, 0.85)
  end
end

function redraw()
  screen.clear()
  screen.level(15)
  screen.move(4, 11); screen.text("HAZE / A2")
  screen.level(10)
  screen.move(4, 25)
  if recording then
    screen.text("Capturing 8 seconds...")
  elseif ready then
    screen.text("Ready: K3 or MIDI")
  else
    screen.text("Live filter: K2 to grab")
  end
  screen.move(4, 41)
  screen.text(string.format("Lift %ddB   Q %d", params:get("hh_gain"), params:get("hh_focus")))
  screen.move(4, 55)
  screen.text(string.format("Breath %d%%  Live %s", params:get("hh_motion"),
    params:get("hh_live") == 2 and "on" or "off"))
  screen.update()
end

function cleanup()
  if capture then clock.cancel(capture) end
  if arp_clock then clock.cancel(arp_clock) end
  if midi_in then midi_in.event = nil end
end
