// Anchor Dock: an upright desk stand with a car-horn style trumpet
// for the BLU View Pro 5G (model B1680V), no case.
// Phone size from BLU's spec sheet: 172.57 x 79.77 x 8.6 mm.
//
// Two prints, no supports:
//   part = "dock"  -> print flat on its base
//   part = "horn"  -> print standing on its wide mouth
// Then push the horn's stub into the socket on the dock's arm.
// part = "fit_test" makes a quick ring to check the phone fits.

part = "dock";          // "dock", "horn", "fit_test" or "assembly" (preview only)

// ---- phone (upright) ----
PW = 79.8;              // width
PH = 172.6;             // height
PT = 8.6;               // thickness
clr = 0.6;              // gap around the phone on each side

// ---- dock ----
tilt   = 70;            // how far back the phone leans, degrees from flat
lipH   = 8;             // front lip height (covers only the bottom bezel)
lipT   = 3;
backT  = 5;
backH  = 112;           // back plate height (stays below the camera)
wall   = 4;
ledge  = 6;             // the phone stands on two small ledges at its corners
chH    = 36;            // sound chamber under the phone (room for the charger plug)
floorT = 4;
baseH  = 10;

// ---- horn ----
armA   = 40;            // horn points this many degrees toward you from straight right
armL   = 52;            // length of the arm that carries the sound out
boreR  = 5.5;           // sound tube radius
stubR  = 8;             // horn stub radius (socket is a little bigger)
bellH  = 60;            // horn length
wallH  = 2;             // horn wall

$fn = 64;
lean = 90 - tilt;
zoff = baseH - 0.5 + (PT + clr + backT) * sin(lean) + (chH + clr + floorT) * cos(lean);
dir  = [cos(armA), -sin(armA), 0];

function W(p) = [p[0], p[1] * cos(lean) + p[2] * sin(lean), -p[1] * sin(lean) + p[2] * cos(lean) + zoff];
P0 = [PW + clr + wall - 3, W([0, PT / 2, -clr - chH / 2])[1], W([0, PT / 2, -clr - chH / 2])[2]];
P1 = P0 + armL * dir;

module box(x0, x1, y0, y1, z0, z1) { translate([x0, y0, z0]) cube([x1 - x0, y1 - y0, z1 - z0]); }
module placed() { translate([0, 0, zoff]) rotate([-lean, 0, 0]) children(); }
module footprint() { linear_extrude(baseH) projection() children(); }
module filled() { hull() { children(); footprint() children(); } }
// a tube with a pointed top so it prints without supports
module tdrop(r, L) rotate([0, 90, 0]) linear_extrude(L) hull() { circle(r); translate([-r * 1.41, 0]) square(0.02, center = true); }

// ---- drawn in the phone's frame: x across, y into the back, z up the phone ----
module pedestal() {
  box(-clr - wall, PW + clr + wall, -clr - lipT, PT + clr + backT, -clr - chH - floorT, lipH);
}
module backrest() {
  hull() {
    box(-clr - wall, PW + clr + wall, PT + clr, PT + clr + backT, -clr - chH - floorT, 0);
    for (x = [-clr - wall + 14, PW + clr + wall - 14])
      translate([x, PT + clr, backH - 14]) rotate([-90, 0, 0]) cylinder(r = 14, h = backT);
  }
}
module gusset(x0) { intersection() { backrest(); box(x0, x0 + wall, -50, 60, -100, 300); } }

module phone_cuts() {
  box(-clr, PW + clr, -clr, PT + clr, -clr, PH + 50);                          // the phone
  box(-clr, PW + clr, -80, -clr + 0.01, lipH, 400);                            // keep the screen clear
  box(-clr - wall - 1, PW + clr + wall + 1, -80, -clr - lipT + 0.01, lipH, 400);
  box(-clr + ledge, PW + clr - ledge, -clr, PT + clr, -clr - chH, -clr + 0.01); // sound chamber
  box(PW / 2 - 4, PW / 2 + 4, PT / 2 - 3, PT + clr + backT + 40, -clr - chH, -clr - chH + 8); // cable out the back
  box(PW / 2 - 4, PW / 2 + 4, PT + clr - 0.01, PT + clr + backT + 1, -clr - chH, -clr - chH / 2); // cable slot up the back
  for (x = [PW / 2 - 23, PW / 2 - 9, PW / 2 + 5, PW / 2 + 19])                 // air slots
    box(x, x + 8, PT + clr - 1, PT + clr + backT + 1, 25, backH - 30);
}

module arm() {
  hull() {
    translate(P0) rotate([0, 0, -armA]) rotate([0, 90, 0]) cylinder(r = stubR + 4, h = armL);
  }
}

module dock() {
  difference() {
    union() {
      placed() backrest();
      filled() placed() pedestal();
      for (x0 = [-clr - wall, PW + clr]) filled() placed() gusset(x0);
      filled() arm();
      linear_extrude(baseH) offset(r = 6) offset(delta = -3) projection() union() { placed() { backrest(); pedestal(); } arm(); }
    }
    placed() phone_cuts();
    // sound path: chamber -> through the side wall -> along the arm -> socket
    translate(W([PW / 2, PT / 2, -clr - chH / 2])) tdrop(boreR, PW / 2 + clr + wall);
    translate(P0) rotate([0, 0, -armA]) tdrop(boreR, armL + 1);
    translate(P1) rotate([0, 0, -armA]) translate([-12, 0, 0]) tdrop(stubR + 0.25, 12.1);
    // pockets under the base for coins or washers
    for (x = [4, 46]) translate([x, 6, -1]) cube([34, 22, baseH - 3]);
  }
}

// ---- the horn: printed standing on its mouth ----
function ri(z) = boreR + 0.18 * (bellH - z) + (z < 22 ? 0.0186 * (22 - z) * (22 - z) : 0);
module horn() {
  N = 40;
  rotate_extrude($fn = 96) polygon(concat(
    [for (i = [0:N]) let(z = bellH * i / N) [ri(z) + wallH, z]],
    [for (i = [N:-1:0]) let(z = bellH * i / N) [ri(z), z]]));
  translate([0, 0, bellH - 0.01]) difference() { cylinder(r = stubR, h = 12); translate([0, 0, -1]) cylinder(r = boreR, h = 14); }
  difference() {   // rolled rim, like a real air horn
    cylinder(r = ri(0) + wallH + 2.2, h = 2.4);
    translate([0, 0, -1]) cylinder(r = ri(0), h = 5);
  }
}

module fit_test() {
  difference() {
    cube([PW + 2 * clr + 6, PT + 2 * clr + 6, 4]);
    translate([3, 3, -1]) cube([PW + 2 * clr, PT + 2 * clr, 6]);
  }
}

if (part == "horn") horn();
else if (part == "fit_test") fit_test();
else if (part == "assembly") {
  color("teal") dock();
  color("silver") translate(P1 + bellH * dir) rotate([0, 0, -armA]) rotate([0, -90, 0]) horn();
  color([0.1, 0.1, 0.12]) placed() translate([0, 0, 0]) cube([PW, PT, PH]);
}
else dock();
