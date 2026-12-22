Engine_Haze : CroneEngine {
    var group, colorBus, mixBus, sample, liveNode, masterNode, voices;
    var busyUntil = 0;

    *new { |context, doneCallback| ^super.new(context, doneCallback); }

    alloc {
        var server = context.server;
        voices = Array.newClear(8);
        colorBus = Bus.audio(server, 1);
        mixBus = Bus.audio(server, 2);
        sample = Buffer.alloc(server, (server.sampleRate * 8).asInteger, 1);

        SynthDef(\hh_color, { |inputL, inputR, wetBus, mix, source=0,
            gain=18, q=35, motion=0.45, breathRate=0.19, wave=0, live=1|
            var left = In.ar(inputL, 1);
            var right = In.ar(inputR, 1);
            var input = Select.ar(source, [left, right, (left + right) * 0.5]);
            var clean = HPF.ar(LeakDC.ar(input), 40) * Lag.kr(gain, 0.08).dbamp;
            var depth = Lag.kr(motion, 0.15);
            var hz = Lag.kr(breathRate, 0.2);
            var masterPhase = Phasor.kr(0, hz * ControlDur.ir, 0, 1);
            var bank = Mix(Array.fill(10, { |k|
                // Use one rate, with different phases per band. Noise gets
                // independent smoothed random motion at nearby rates.
                var phase = (masterPhase + (k * 0.381966)).wrap(0, 1);
                var mod = Lag.kr(Select.kr(wave, [
                    (phase * (2 * pi)).sin,
                    1 - ((phase - 0.5).abs * 4),
                    (phase * 2) - 1,
                    ((phase < 0.5) * 2) - 1,
                    LFNoise1.kr(hz * (0.87 + (k * 0.043)))
                ]), 0.065);
                var maxCents = if(k < 2, { 0 }, { k.linlin(2, 9, 6, 32) });
                var freq = 110 * (k + 1) * (mod * depth * maxCents / 100).midiratio;
                var weight = (k + 1).pow(-0.24);
                var gainDB = depth * mod * if(k < 2, { 3 }, { 9 });
                BPF.ar(clean, freq, Lag.kr(q, 0.12).reciprocal) * gainDB.dbamp * weight;
            }));
            var colored = (bank * 0.50).tanh * 0.80;
            Out.ar(wetBus, colored);
            Out.ar(mix, (colored * Lag.kr(live, 0.08)) ! 2);
        }).add;

        SynthDef(\hh_grab, { |wetBus, buf|
            RecordBuf.ar(In.ar(wetBus, 1), buf, loop: 0, doneAction: 2);
        }).add;

        SynthDef(\hh_note, { |mix, buf, speed=1, amp=0.22, gate=1, pan=0|
            var rate = speed * BufRateScale.kr(buf);
            var frames = BufFrames.kr(buf);
            // Leave space for the complete envelope; never read off the end.
            var dur = (BufDur.kr(buf) * 0.94 / speed).min(2.4);
            var maxStart = ((frames * 0.98) - (dur * rate * SampleRate.ir)).max(0);
            var start = Rand(0, 1) * maxStart;
            var sig = PlayBuf.ar(1, buf, rate, startPos: start, loop: 0);
            var shape = EnvGen.ar(Env.linen(0.04, 0.82, 0.14), timeScale: dur, doneAction: 2);
            var held = EnvGen.ar(Env.asr(0.01, 1, 0.12), gate, doneAction: 2);
            Out.ar(mix, Pan2.ar(sig * shape * held * amp, pan));
        }).add;

        SynthDef(\hh_output, { |mix, out, level=0.4|
            var sig = LeakDC.ar(In.ar(mix, 2)) * Lag.kr(level, 0.1);
            Out.ar(out, Limiter.ar(sig, 0.68, 0.005));
        }).add;

        server.sync;
        group = Group.head(context.xg);
        liveNode = Synth.head(group, \hh_color, [
            \inputL, context.in_b[0].index, \inputR, context.in_b[1].index,
            \wetBus, colorBus.index, \mix, mixBus.index]);
        masterNode = Synth.tail(group, \hh_output, [\mix, mixBus.index, \out, context.out_b.index]);

        this.addCommand("gain", "f", { |m| liveNode.set(\gain, m[1].clip(0, 42)) });
        this.addCommand("focus", "f", { |m| liveNode.set(\q, m[1].clip(10, 95)) });
        this.addCommand("motion", "f", { |m| liveNode.set(\motion, m[1].clip(0, 1)) });
        this.addCommand("breathRate", "f", { |m| liveNode.set(\breathRate, m[1].clip(0.02, 4)) });
        this.addCommand("breathWave", "i", { |m| liveNode.set(\wave, m[1].clip(0, 4)) });
        this.addCommand("source", "i", { |m| liveNode.set(\source, m[1].clip(0, 2)) });
        this.addCommand("live", "f", { |m| liveNode.set(\live, m[1].clip(0, 1)) });
        this.addCommand("level", "f", { |m| masterNode.set(\level, m[1].clip(0, 1)) });

        this.addCommand("grab", "f", {
            if(Main.elapsedTime >= busyUntil, {
                busyUntil = Main.elapsedTime + 8.1;
                voices.do({ |voice| voice.tryPerform(\free) });
                Synth.after(liveNode, \hh_grab, [\wetBus, colorBus.index, \buf, sample.bufnum]);
            });
        });
        this.addCommand("play", "iif", { |m|
            var slot = m[1].clip(0, 7);
            var speed = ((m[2] - 45).midiratio).clip(0.125, 8);
            var node;
            if((busyUntil > 0) and: { Main.elapsedTime >= busyUntil }, {
                voices[slot].tryPerform(\release, 0.06);
                node = Synth.before(masterNode, \hh_note, [\mix, mixBus.index, \buf, sample.bufnum,
                    \speed, speed, \amp, m[3].clip(0, 1) * 0.9, \pan, rrand(-0.28, 0.28)]);
                voices[slot] = node;
                node.onFree({ if(voices[slot] === node, { voices[slot] = nil; }); });
            });
        });
        this.addCommand("stop", "i", { |m| voices[m[1].clip(0, 7)].tryPerform(\release, 0.12) });
    }

    free {
        group.tryPerform(\freeAll);
        group.tryPerform(\free);
        sample.tryPerform(\free);
        colorBus.tryPerform(\free);
        mixBus.tryPerform(\free);
    }
}
