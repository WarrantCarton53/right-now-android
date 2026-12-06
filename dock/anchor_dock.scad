// Anchor Dock: a sideways desk stand with a built-in horn
// for the BLU View Pro 5G (model B1680V), no case.
// Phone size from BLU's spec sheet: 172.57 x 79.77 x 8.6 mm.
// Print on its base (flat side down). PETG or PLA, 0.2 mm layers,
// 15% infill, no supports needed.
//
// Change part to "fit_test" for a quick 10-minute ring that checks the fit.

part = "dock";          // "dock" or "fit_test"

// ---- phone ----
PL = 172.6;             // length (becomes the width of the dock)
PW = 79.8;              // width (becomes the height on the stand)
PT = 8.6;               // thickness
clr = 0.6;              // gap around the phone on each side

// ---- dock ----
tilt   = 65;            // how far back the phone leans, degrees from flat
lipH   = 6;             // front lip height (holds the phone's lower edge)
lipT   = 3;             // front lip thickness
floorT = 4;             // ledge under the phone
backT  = 5;             // back plate thickness
backH  = 72;            // back plate height along the phone
wall   = 4;
chX    = 32;            // space at the phone's charging end for the plug
hornD  = 28;            // how far the horn mouth comes forward
baseH  = 8;             // base plate thickness
cam    = 70;            // camera bump relief at the top end of the phone

$fn = 40;
XR = PL + clr + chX + wall;          // right edge of the dock
XA = PL + clr;                       // where the sound chamber starts
peak = 0.8;                          // roof slope inside the horn, steep enough to print without supports
mouthW = XR - 2 - (XA + 0.5);
roofTop = PW + clr + peak * mouthW / 2;
lean = 90 - tilt;
zoff = baseH - 0.5 + (PT + clr + backT) * sin(lean) + (clr + floorT) * cos(lean);

module box(x0, x1, y0, y1, z0, z1) {
  translate([x0, y0, z0]) cube([x1 - x0, y1 - y0, z1 - z0]);
}

// Everything below is drawn in the phone's own frame:
// x = along the phone, y = into the back, z = up the slope.
module placed() { translate([0, 0, zoff]) rotate([-lean, 0, 0]) children(); }
module footprint() { linear_extrude(baseH) projection() children(); }
module filled() { hull() { children(); footprint() children(); } }

module ledge() {
  union() {
    box(-clr - wall, PL + clr, -clr - lipT, PT + clr + backT, -clr - floorT, -clr);   // floor
    box(-clr - wall, PL + clr, -clr - lipT, -clr, -clr - floorT, lipH);               // front lip
    box(-clr - wall, -clr, -clr - lipT, PT + clr, -clr - floorT, 25);                 // end stop
  }
}
module backrest() { box(-clr - wall, XR, PT + clr, PT + clr + backT, -clr - floorT, backH); }
module hornblock() { box(XA, XR, -clr - hornD, PT + clr + backT, -clr - floorT, roofTop + wall); }
module gusset(x0) { intersection() { backrest(); box(x0, x0 + wall, -50, 50, -50, 200); } }

module cuts() {
  // the phone, open at the top and the front
  box(-clr, PL + clr, -clr, PT + clr, -clr, PW + 60);
  box(-clr, PL + clr, -80, -clr + 0.01, lipH, 200);
  // sound chamber around the whole charging end (speaker + port), with a peaked roof
  hull() {
    box(XA - 0.01, XA + chX, -clr, PT + clr, 1, PW + clr);
    box(XA + chX / 2 - 0.5, XA + chX / 2 + 0.5, -clr, PT + clr, 1, PW + clr + peak * chX / 2);
  }
  // horn: widens from the chamber out to a mouth facing you
  hull() {
    box(XA + 3, XA + chX - 3, -clr - 0.5, -clr + 0.5, 8, PW - 8);
    box(XA + 0.5, XR - 2, -clr - hornD - 1, -clr - hornD, 2, PW + clr);
    box(XA + 0.5 + mouthW / 2 - 0.5, XA + 0.5 + mouthW / 2 + 0.5, -clr - hornD - 1, -clr - hornD, 2, roofTop);
  }
  // charger cable: a slot from the port out the side, open at the top
  box(XA + chX - 1, XR + 1, PT / 2 - 3.2, PT / 2 + 3.2, PW / 2 - 3.2, roofTop + wall + 1);
  // room for the camera bump
  box(-clr, cam, PT + clr - 0.01, PT + clr + 2.5, -clr + 6, backH + 1);
  // air slots so the phone stays cool on the charger
  for (x = [82, 100, 118, 136]) box(x, x + 10, PT + clr - 1, PT + clr + backT + 1, 10, backH - 12);
}

module dock() {
  difference() {
    union() {
      placed() backrest();
      filled() placed() ledge();
      filled() placed() hornblock();
      for (x0 = [-clr - wall, 70, PL + clr]) filled() placed() gusset(x0);
      linear_extrude(baseH) offset(r = 3) projection() placed() { backrest(); ledge(); hornblock(); }
    }
    placed() cuts();
    // pockets under the base: fill with coins or washers for weight
    for (x = [6, 56, 106]) translate([x, 8, -1]) cube([40, 24, 6]);
  }
}

module fit_test() {
  difference() {
    cube([PL + 2 * clr + 6, PT + 2 * clr + 6, 4]);
    translate([3, 3, -1]) cube([PL + 2 * clr, PT + 2 * clr, 6]);
  }
}

if (part == "fit_test") fit_test(); else dock();
