# FindTag collar case

For a medium or large dog: 66 x 48 x 24 mm with the collar ears, about 28 g in PETG.

| File | Part | Print settings |
|---|---|---|
| `findtag-collar-base.stl` | Base with collar slots | PETG, 4 walls, 30% infill |
| `findtag-collar-lid.stl` | Lid | PETG, 4 walls, 30% infill |
| `findtag-collar-tray.stl` | Tray between the cell and the boards | PETG, solid |

No supports; the files already lie the right way up.

## Parts

ESP32-C3 Super Mini, 103040 LiPo cell, TP4056 USB-C charger with protection (28 x 17 mm),
SS12D00 slide switch with a 4 mm knob, 4 x M2x8 self-tapping screws, 25 mm collar, thin foam tape.
**Measure your own parts before printing.** A cell thicker than 10.8 mm would be squeezed by the lid.

## Wiring

    cell        -> TP4056 B+ and B-
    TP4056 OUT+ -> switch -> ESP32 5V
    TP4056 OUT- -> ESP32 GND

## Assembly

Never solder inside the case with the cell in it.

1. On the bench, without the cell, solder the charger, switch and ESP32 together.
2. Lay foam tape in the base and put the cell in, leads towards the tray's notch.
3. Fit the tray and pass the cell leads up through the notch.
4. Solder the cell leads to B+ and B- last, one at a time. Check polarity and cover each joint.
5. Foam tape under both boards, then set them in. Fix the switch with hot glue so it cannot be pushed inwards.
6. Close the lid with the screws. Do not force it.

## Safety

- **Switch OFF before plugging USB into the ESP32.** With it on, 5 V can reach the cell.
- Most TP4056 modules charge at 1 A, which is likely to run hot in a closed case. Change the
  programming resistor from 1.2 k to about 3 k (about 400 mA).
- Charge with the switch off and the case off the dog, somewhere you can see it.
- Not waterproof: water can get in at the USB hole and the switch slot.
- Stop using it if the case cracks or the cell swells. Chewing or stepping on it could crush the cell.
- The collar does not break away. **Never put it on a child's neck.**
- Nothing here has been printed or tested. Have someone who knows LiPo cells check a build before use.
