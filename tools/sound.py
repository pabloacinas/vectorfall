"""Generate short mono PCM field effects using deterministic noise and oscillators."""
from pathlib import Path
import numpy as np
import wave

rate = 24000
rng = np.random.default_rng(180)
out = Path('app/src/main/assets')
for index, duration in enumerate([.24, .16, .43, .52, .48, .34, .41, .47, .24, .83, .91, .88, .78, .68, .64, .48]):
    t = np.arange(int(rate * duration)) / rate
    white = rng.normal(0, 1, len(t))
    x = t / duration

    def low(n):
        return np.convolve(white, np.ones(n) / np.sqrt(n), 'same')

    def sine(f):
        return np.sin(2 * np.pi * f * t)

    if index < 7:
        hz = [165, 201, 102, 80, 68, 510, 325][index]
        y = (white * .8 + low(11) * .9) * np.exp(-x * 19)
        y += (low(52) * .55 + sine(hz * (1 - .25 * x))) * np.exp(-x * 6)
        y += np.roll(y, int(rate * .073)) * .2
        if index >= 5:
            y += sine(hz * (2 - x)) * np.exp(-x * 4)
    elif index == 7:
        y = (sine(56) + low(100) * .2) * (np.exp(-t * 26) + .62 * np.exp(-np.abs(t - .16) * 31))
    elif index == 8:
        y = (low(38) + .23 * white) * np.exp(-x * 8)
    elif index == 9:
        y = low(7) * .18 + sine(113 + x * 20) * .18
        y += (low(35) + .5 * sine(325)) * np.exp(-np.abs(x - .81) * 33)
    elif index == 10:
        y = sine(600 + 95 * np.sin(x * 4)) * np.sin(x * np.pi)
    elif index == 15:
        y = np.clip(sine(380 + 84 * np.sin(x * 26)) * 3, -1, 1) * .38 + white * .3
    else:
        f = [94, 58, 117, 78][index - 11]
        y = (low(34) * .7 + np.tanh(sine(f + 8 * np.sin(x * 5)) * 4)) * np.sin(x * np.pi)
    with wave.open(str(out / f'field{index}.wav'), 'wb') as sound:
        sound.setparams((1, 2, rate, 0, 'NONE', ''))
        sound.writeframes((np.clip(y / np.max(np.abs(y)), -1, 1) * 31000).astype('<i2').tobytes())
