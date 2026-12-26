# FindTag tracker

A flat oval tracker with a location-pin mark and a hole for a split ring: 71 x 50 x 8.6 mm, about 15 g of
filament. The cell and the two boards lie side by side. No switch.

![The tracker](tracker.png)

| File | Part | Print settings |
|---|---|---|
| `findtag-tracker-base.stl` | Base | PETG, 3 walls, 15% infill |
| `findtag-tracker-lid.stl` | Lid | PETG, 3 walls, 15% infill |

The files already lie the right way up, so do not rotate them. The base needs no supports. The lid is
laid out with the pin-mark face upward, so that face comes out smooth: **turn supports on for the lid**
(normal, on build plate only). Its two pillars touch the bed and the supports peel off the inner side; pull
gently near the thin lip.

**Quicker print** (times from Anycubic Slicer Next, heating not counted): 0.28 mm layers, no ironing,
2 wall loops, 10% infill, no brim; for the lid's support: normal, on build plate only, 1 top interface
layer, 0 bottom, rectilinear, 5 mm spacing. Lid about 25 min (about 44 min with 3 walls and default
support, 1 h 15 min with ironing as well), base about 17 min.
`findtag-tracker-lid-25min.gcode` is the lid already sliced that way for Anycubic PLA on a textured or
PEI plate at 60 C.

**Printing on an Anycubic Kobra 2 Neo, 0.4 nozzle:** 0.2 mm layers, 3 wall loops, 15% infill, supports
off for the base and on for the lid, no brim needed. PLA is fine for a first fit test. For real use print in PETG: PLA turns soft at
about 55-60 C (a parked car, strong sun) and cracks more easily. The `findtag-collar-*.stl` and
`findtag-keychain-*.stl` files are older versions.

## Parts

- ESP32-C3 Super Mini
- 402530 LiPo cell, with its protection board
- TP4056 USB-C charger module with protection (28 x 17 mm)
- 2 x 1N5819 diode
- 1 x AO3401 P-channel MOSFET
- 1 x 100 k resistor, and 1 x 10 k resistor for the charger
- 2 x M2x5 self-tapping screws, a split ring, thin double-sided foam tape
- A USB-C cable whose plug grip is no bigger than 13 x 6 mm

**Measure the cell before printing.** A 402530 cell is 4 x 25 x 30 mm and usually holds about
250 mAh, so a label saying 500 mAh is doubtful; a real 500 mAh cell is usually bigger. The space takes
at most 4.5 mm thick x 25 mm wide x 31 mm long. Never squeeze a bigger cell in.

## Wiring

    cell               -> TP4056 B+ and B-
    TP4056 OUT+        -> AO3401 drain
    AO3401 gate        -> TP4056 IN+, and through 100 k to GND
    AO3401 source      -> diode 1 -> ESP32 5V       (stripe faces the ESP32)
    TP4056 IN+         -> diode 2 -> AO3401 source  (stripe faces the AO3401)
    TP4056 OUT-        -> ESP32 GND

On the usual SOT-23 package, pin 1 is the gate, pin 2 the source and pin 3 the drain; check your
part's datasheet.

Why: with no switch the tag is always on. These parts are meant to run the ESP32 from USB while
charging, so that the charger sees only the cell and can end the charge. Diode 1 keeps the 5 V from
the ESP32's own USB socket away from the cell.

## Layout

![Inside, lid off](tracker-inside.png)

Grey: cell. Green: charger, socket in the recess. Blue: ESP32, antenna towards the curved side away
from the cell. Black: room for the diodes, MOSFET and resistor, behind a low wall that keeps bare joints off the cell.
The cell's leads go over that wall.

## Assembly

Never solder inside the case with the cell in it.

1. **Charger resistor first.** Replace the programming resistor (1.2 k, often marked `122`) with 10 k
   (`103`), and check with a meter that it reads 10 k. Do this and check it on every unit. As bought,
   the module charges at 1 A, about four times what this cell takes, which can start a fire.
2. On the bench, without the cell, solder the charger, MOSFET, diodes, resistor and ESP32 together
   with short wires, long enough to lay the parts out as in the picture. Solder wires flat to the
   pads; pin headers do not fit. Cover every bare joint.
3. Plug USB into the charger, still without the cell: the ESP32 should start. Unplug.
4. Tape the charger into the base with its socket through the wall, then tape down the ESP32.
5. Tape the cell in its space and lead its wires round the open end of the divider.
6. Solder the cell leads to B+ and B- last, one at a time. Check polarity and cover each joint.
7. Clean every bit of support off the lid. Check that no wire or part lies on either screw post, then
   press the lid on and drive the two screws from underneath. Use M2x5, never longer: a long screw comes
   out through the lid. Do not force them. Thread the split ring through the hole. The pin mark can be
   painted, or printed with a filament change.

## Safety

- Charge where you can watch it, not overnight. Unplug when the full light comes on; if it has not
  after about 4 hours, unplug and check the wiring.
- Not waterproof: the USB socket is open. Keep it out of rain and washing.
- The case is thin and can be chewed, bent or crushed. Stop using it if it cracks or the cell swells.
- The firmware does not yet sleep between signals, so expect less than a day per charge (estimate).
- Selling it, especially for children, needs safety certification.
- Nothing here has been printed or tested. Have someone who knows LiPo cells check a build before use.
