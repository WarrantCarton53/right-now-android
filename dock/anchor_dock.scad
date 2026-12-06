// Anchor Dock: an upright desk stand with hot-rod style mufflers and exhaust pipes
// for the BLU View Pro 5G (model B1680V), no case.
// Phone size from BLU's spec sheet: 172.57 x 79.77 x 8.6 mm.
//
// The phone's bottom speaker plays into a chamber under the phone. The sound
// runs through both side mufflers and comes out of four exhaust pipes aimed at you.
//
// Prints, no supports:
//   part = "dock"      -> print flat on its base
//   part = "pipe"      -> print 4, standing on the plug end
//   part = "fit_test"  -> quick ring to check the phone fits

part = "dock";          // "dock", "pipe", "fit_test" or "assembly" (preview only)

// ---- phone (upright) ----
PW = 79.8;  PH = 172.6;  PT = 8.6;
clr = 0.7;              // gap around the phone on each side

// ---- dock ----
tilt = 70;  lipH = 8;  lipT = 3;  backT = 5;  backH = 112;  wall = 4;
chH = 32;               // chamber under the phone (room for the charger plug)
floorT = 4;  baseH = 10;
rib = 2.4;              // the phone stands on two thin ribs, so the speaker stays open
ribX = 10;              // ribs sit this far in from each side (clear of the rounded corners)
plugW = 22;  plugH = 15; // cable opening at the back: big enough to push the USB-C plug through

// ---- mufflers + pipes ----
mW = 46;  mTop = 56;  mR = 12;  // muffler width, height, corner rounding
boreR = 5.5;  stubR = 8;  pipeL = 42;

$fn = 64;
lean = 90 - tilt;
zoff = baseH - 0.5 + (PT + clr + backT) * sin(lean) + (chH + clr + floorT) * cos(lean);
function W(p) = [p[0], p[1] * cos(lean) + p[2] * sin(lean), -p[1] * sin(lean) + p[2] * cos(lean) + zoff];
C  = W([PW / 2, PT / 2, -clr - chH / 2]);                  // middle of the sound chamber
yF = W([0, -clr - lipT, -clr - chH - floorT])[1] - 14;      // muffler front
yB = W([0, PT + clr + backT, 40])[1];                       // muffler back
xL0 = -clr - wall - mW + 2;  xL1 = -clr - wall + 2;         // left muffler
xR0 = PW + clr + wall - 2;   xR1 = PW + clr + wall + mW - 2; // right muffler
pipeZ = baseH + 17;                                         // exhaust height
pipeDX = 12.5;                                              // two pipes per side, side by side

module box(x0, x1, y0, y1, z0, z1) { translate([x0, y0, z0]) cube([x1 - x0, y1 - y0, z1 - z0]); }
module placed() { translate([0, 0, zoff]) rotate([-lean, 0, 0]) children(); }
module footprint() { linear_extrude(baseH) projection() children(); }
module filled() { hull() { children(); footprint() children(); } }
// tube with a pointed top so it prints without supports; runs along +x
module tdrop(r, L) rotate([0, 90, 0]) linear_extrude(L) hull() { circle(r); translate([-r * 1.41, 0]) square(0.02, center = true); }

// ---- phone frame: x across, y into the back, z up the phone ----
module pedestal() { box(-clr - wall, PW + clr + wall, -clr - lipT, PT + clr + backT, -clr - chH - floorT, lipH); }
module backrest() {
  hull() {
    box(-clr - wall, PW + clr + wall, PT + clr, PT + clr + backT, -clr - chH - floorT, 0);
    for (x = [-clr - wall + 14, PW + clr + wall - 14])
      translate([x, PT + clr, backH - 14]) rotate([-90, 0, 0]) cylinder(r = 14, h = backT);
  }
}
module gusset(x0) { intersection() { backrest(); box(x0, x0 + wall, -50, 60, -100, 300); } }
module phone_cuts() {
  box(-clr, PW + clr, -clr, PT + clr, -clr, PH + 50);                                  // the phone
  hull() {                                                                              // eased entry
    box(-clr, PW + clr, -clr, PT + clr, lipH - 2, lipH - 1.99);
    box(-clr - 1.5, PW + clr + 1.5, -clr - 1.5, PT + clr, lipH + 0.01, lipH + 0.02);
  }
  box(-clr - wall - 1, PW + clr + wall + 1, -90, -clr - 0.01, lipH, 400);              // screen stays clear
  difference() {                                                                        // sound chamber with two ribs
    box(-clr, PW + clr, -clr, PT + clr, -clr - chH, -clr + 0.01);
    for (x = [ribX, PW - ribX - rib]) box(x, x + rib, -clr - 1, PT + clr + 1, -clr - chH - 1, -clr);
  }
  // charger: big opening at the back of the chamber so the plug pushes through
  hull() for (s = [-1, 1]) translate([PW / 2 + s * (plugW / 2 - plugH / 2), PT / 2, -clr - chH + plugH / 2])
    rotate([-90, 0, 0]) cylinder(r = plugH / 2, h = 80);
  for (x = [PW / 2 - 23, PW / 2 - 9, PW / 2 + 5, PW / 2 + 19])                          // air slots
    box(x, x + 8, PT + clr - 1, PT + clr + backT + 1, 25, backH - 30);
}

// ---- mufflers ----
module muffler(x0, x1) {
  hull() {
    box(x0, x1, yF, yB, baseH - 0.5, baseH);
    for (x = [x0 + mR, x1 - mR]) translate([x, yF, mTop - mR]) rotate([-90, 0, 0]) cylinder(r = mR, h = yB - yF);
  }
}
module muffler_cavity(x0, x1) {
  ch = 12;   // 45-degree shoulders and a short flat ceiling, so it prints without supports
  hull() {
    box(x0 + wall, x1 - wall, yF + wall, yB - wall, baseH + 1.5, mTop - wall - ch);
    box(x0 + wall + ch, x1 - wall - ch, yF + wall, yB - wall, baseH + 1.5, mTop - wall);
  }
}
// hot-rod flames on the outside of each muffler
module flame2d() {
  polygon([[0,4],[9,1],[20,5],[28,0],[38,7],[52,5],[43,11],[50,17],[36,14],[30,23],[24,13],[13,16],[17,9],[5,10]]);
}
fl = min((yB - yF - 18) / 52, (mTop - mR - baseH - 8) / 23);
module flameR(x) translate([x, yF + 9, baseH + 4]) rotate([90, 0, 90]) linear_extrude(1.2) scale(fl) flame2d();

module dock() {
  difference() {
    union() {
      placed() backrest();
      filled() placed() pedestal();
      for (x0 = [-clr - wall, PW + clr]) filled() placed() gusset(x0);
      muffler(xL0, xL1);
      muffler(xR0, xR1);
      flameR(xR1 - 0.01);
      mirror([1, 0, 0]) flameR(-xL0 - 0.01);
      linear_extrude(baseH) offset(r = 6) offset(delta = -3) projection() union() {
        placed() { backrest(); pedestal(); }
        muffler(xL0, xL1); muffler(xR0, xR1);
      }
    }
    placed() phone_cuts();
    muffler_cavity(xL0, xL1);
    muffler_cavity(xR0, xR1);
    // sound: chamber -> both mufflers
    translate([xL0 + wall, C[1], C[2]]) tdrop(boreR, xR1 - xL0 - 2 * wall);
    // exhaust sockets on the front of each muffler
    for (xc = [(xL0 + xL1) / 2, (xR0 + xR1) / 2], d = [-pipeDX, pipeDX])
      translate([xc + d, yF + wall + 1, pipeZ]) rotate([0, 0, -90]) tdrop(stubR + 0.25, wall + 2);
    // pockets under the base for coins or washers
    for (x = [6, 44]) translate([x, C[1] - 8, -1]) cube([30, 22, baseH - 3]);
  }
}

// ---- exhaust pipe: printed standing on its plug ----
module pipe() {
  difference() {
    union() {
      cylinder(r = stubR, h = 12.5);                                  // plug into the muffler
      translate([0, 0, 12]) cylinder(r = 11.5, h = 3);                // collar
      translate([0, 0, 15]) cylinder(r1 = 10, r2 = 10.8, h = pipeL - 8);
      translate([0, 0, 15 + pipeL - 8]) cylinder(r1 = 10.8, r2 = 12.3, h = 8);   // flared tip
    }
    translate([0, 0, -1]) cylinder(r = boreR, h = 14);
    translate([0, 0, 12.9]) cylinder(r1 = boreR, r2 = 9.3, h = pipeL - 6);       // widens toward the tip
    translate([0, 0, 12.9 + pipeL - 6.01]) cylinder(r1 = 9.3, r2 = 10.3, h = 8.2);
    translate([0, 0, 15 + pipeL]) rotate([0, 22, 0]) translate([-30, -30, 0]) cube([60, 60, 30]);  // angled cut
  }
}

module fit_test() {
  difference() {
    cube([PW + 2 * clr + 6, PT + 2 * clr + 6, 4]);
    translate([3, 3, -1]) cube([PW + 2 * clr, PT + 2 * clr, 6]);
  }
}

if (part == "pipe") pipe();
else if (part == "fit_test") fit_test();
else if (part == "assembly") {
  color("teal") dock();
  for (xc = [(xL0 + xL1) / 2, (xR0 + xR1) / 2], d = [-pipeDX, pipeDX])
    color("silver") translate([xc + d, yF + wall + 1 - 12, pipeZ]) rotate([90, 0, 0]) translate([0, 0, -12]) pipe();
  color([0.1, 0.1, 0.12]) placed() cube([PW, PT, PH]);
}
else dock();
