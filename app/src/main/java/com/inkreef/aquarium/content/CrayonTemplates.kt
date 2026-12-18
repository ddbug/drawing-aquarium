package com.inkreef.aquarium.content

// Generated from the development sheets by make_templates.py; one bit per cell.
internal object CrayonTemplates {
    data class Entry(val kind: ReefKind, val view: ArtView, val aspect: Float, val rows: String)
    val entries = listOf(
        Entry(ReefKind.TURTLE, ArtView.SIDE, 1.74695f, "f80,3fc0,7fe0,7ff0,fff0,1fff0,1fff8,3fff8,3fffc,e3fffc,1e3fffe,1f7fffe,1fffffe,1fffffe,1ffffff,ffffff,7fffff,1fffff,7ffff,ffff,fffc,f03c,f01c,f01e,301c"),
        Entry(ReefKind.TURTLE, ArtView.TOP, 0.88934f, "3800,7c00,fe00,fe00,fe00,e0fe0e,1f1ff1f,1ffffff,ffffff,7ffffc,1ffff8,1ffffc,3ffffc,3ffffc,3ffffc,7ffffc,3ffffc,3ffffc,1ffffc,1ffff8,3ffffc,7ffffe,ffffbf,fc2c1f,78000e"),
        Entry(ReefKind.TURTLE, ArtView.SIDE, 1.76025f, "f80,3fe0,7fe0,fff0,fff8,1fff8,3fffc,3fffc,3fffe,7fffe,67fffe,ffffff,1ffffff,1ffffff,1ffffff,1ffffff,1ffffff,1ffffff,ffffff,2fffff,fbefc,f803c,f003c,f003c,f003c"),
        Entry(ReefKind.TURTLE, ArtView.TOP, 1.12008f, "1e00,7e00,fc00,41f800,1e3e000,1f3e000,1fff800,fffc00,3ffe20,1ffff8,1ffffe,1ffffe,3fffff,7fffc3,7fffc0,7bffc0,f3ffc0,70ffc0,707f80,7003c0,7003e0,3001e0,2000f0,70,30"),
        Entry(ReefKind.FISH, ArtView.SIDE, 1.71595f, "3c00,7c00,f800,f801,7f803,1ffc0f,3ffe0f,7fff1f,7fffbf,fffffe,1fffffe,1fffffe,1fffffe,fffffe,fffffe,1ffffbe,1ffff3e,ffff1e,7ffc0e,3ff806,ff002,1f000,f000,7000,3000"),
        Entry(ReefKind.OCTOPUS, ArtView.FRONT, 1.22788f, "f800,1fe00,3fe00,3ff00,3ff80,7ff80,7ff80,7ff80,3ff80,3ff00,1ff00,3ff80,3ffff0,7ffffc,e7ffcc,cefee6,cdff76,1d9b7b6,19b65b3,11b6c91,1b6c98,336d98,236d8c,66cc0,264c0"),
        Entry(ReefKind.SEAWEED, ArtView.FIXED, 1.06044f, "2000,3000,3860,101840,181c60,c3c60,c3c70,c7c70,18c38f1,ce39f3,efb9f3,77d9e6,73ddc6,71ddde,78dfde,7edefe,3edede,1fddfc,7dff0,36fe0,3ffc0,1ffc0,ff80,7f00,7f00"),
        Entry(ReefKind.CORAL, ArtView.FIXED, 1.54294f, "12080,9a0a0,18e0b0,1ce2f0,1c6ef0,cc6ec0,c4c6c6,7ec3cf,3fd3cf,83d18e,1c1d18c,1f0f0cc,f061ff,3377fe,7133f7,ffb3c1,4ffec0,fe70,7e30,3c30,3c00,3c00,1c00,3e00,3e00"),
        Entry(ReefKind.HUMAN, ArtView.SIDE, 0.30913f, "fffc0,3ffffe,1ffffe,ffffff,1fffffc,7ffff0,3fff00,ff00,1ff80,3ffe0,7ffe0,7ffc0,fffc0,fffc0,fffc0,7ff80,7ffc0,7ffc0,7ffc0,1ff00,1ff00,ff00,1ff00,3fff00,7fff00"),
        Entry(ReefKind.OCTOPUS, ArtView.TOP, 1.24450f, "18000,c060,40f0,61c0,806180,f86180,7e6380,3e7300,77f0c,3fe3e,1ffff,fff1,1bfffe0,ffff00,e27f80,7fc0,fdf8,1ccfc,3cc0c,78e06,60702,40300,60300,40300,300"),
        Entry(ReefKind.FISH, ArtView.TOP, 1.65035f, "c000,1c000,3c000,3c000,3c000,7c001,7800f,1ff01f,7ffe1e,ffffbe,1fe7cfc,1fcfcdc,1e7ff3c,1e3dffe,1ffdfbf,ffff1f,7ffc0f,1ff000,78000,7c000,3c000,3c000,3c000,1c000,c000"),
        Entry(ReefKind.OCTOPUS, ArtView.SIDE, 1.50653f, "3c0000,7f0000,ff0000,ff8000,1ff83e4,1ff83fc,1ffc7fc,1ffcf08,1fffef0,1fffdf8,1ffffff,1ffffdf,ffffc6,7fffe0,3bfffe,1ffff,1ffbf,1ffc0,1fdf8,1fefc,fe7e,f706,3b80,be0,9e0"),
        Entry(ReefKind.HUMAN, ArtView.SIDE, 0.87553f, "7e00,ff00,1ff80,1ff80,1ff80,61ff88,1e0fe0f,1ffffff,1ffffff,7ffc0,1ff00,ff00,ff00,1ff00,1ff00,1ff80,1ff80,3ef80,1e780,1c380,3c3c0,381c0,781e0,f81f0,1f81f8"),
        Entry(ReefKind.TURTLE, ArtView.SIDE, 1.82500f, "3f00,7f80,60ffc0,f1ffe0,1f9fff0,1fbfff8,1fffff8,1fffffc,1fffffc,fffffe,7fffff,7fffe,3fffe,3fffc,3fffc,3fffc,3e73e,1f03e,1f01f,1f01f,f00f,f803,7800,3800,1800"),
        Entry(ReefKind.TURTLE, ArtView.TOP, 1.17043f, "1e003c,1f00fe,f80fc,7dff8,7fff0,3ffe0,3fff0,3fff0,7fff8,fffffc,1fffffc,1fffffe,1ffffff,fffffe,77fffc,7fff8,3fff0,3fff0,7fff0,7fff8,f80fc,f807e,1f003e,1e001e,c0000"),
        Entry(ReefKind.OCTOPUS, ArtView.FRONT, 1.06101f, "fc00,1ff00,7ff80,7ffc0,fffc0,fffe0,ffbe0,fffe0,7ffe0,7ffe0,3ffc0,1ff80,73fffc,fffffe,dfffe6,18fffe3,19fff7b,3dfbdc,336ccc,337eec,73366c,633666,77670,66600,7400"),
        Entry(ReefKind.SEAWEED, ArtView.FIXED, 0.87488f, "1800,c1c00,c1c00,180c08,180e18,381c18,393c38,1393878,1bdb8f0,1fdb9c0,1ddd9c3,eefdc6,ef6dc6,67ffc6,3bffce,3ffffc,3ffff8,1effe0,fffe0,3ffc0,1ffc0,ffc0,7f80,7f00,3f00"),
        Entry(ReefKind.CORAL, ArtView.FIXED, 1.05093f, "6000,7840,47870,263070,369e70,1e9e60,78c66,83cffe,f0e7fc,f07700,33be0c,1b9c0f,19d9c8f,1ff1cfe,ffb8f8,73bfe0,1ffe0,fe78,7c00,7c00,7c00,3c00,7c00,7c00,7c00"),
        Entry(ReefKind.TURTLE, ArtView.TOP, 1.31869f, "c0000,e00e0,f01f0,f1bf0,7ffe0,7ffc0,3ffe0,7fff0,fffff8,1fffff8,1fffffc,1ffffff,1ffffff,1fffffe,fffffc,fffff8,7fff8,7fff8,3fff0,3fff8,7defc,f807c,f803c,f803c,e0000"),
        Entry(ReefKind.FISH, ArtView.SIDE, 2.32143f, "f00,1f00,1e00,3e00,7c00,7fc00,ffc00,1fff00,1fff00,3fff80,3fffc0,7fffc0,7fffe0,7fffe7,ffffef,1ffffff,1f78ffe,1dfbf7e,ff9fe,ff03e,fc01e,fc00e,dc00e,4e007,c007"),
        Entry(ReefKind.FISH, ArtView.SIDE, 0.83077f, "c0,1e0,3c0,3e0,7e0,1ffe0,ffff0,3ffffe,ffffff,ffffff,1ffffff,1ffffff,1ffffff,ffffff,7fffff,3fffff,1fffff,7fff0,7fe0,7e0,3e0,3e0,1e0,1e0,e0"),
        Entry(ReefKind.FISH, ArtView.SIDE, 1.80556f, "1f00,3f00,3c00,7fc00,ffc00,3fff00,3fff00,7fff80,7fffc0,1ffffe0,1e3c7e0,1ffc3f0,3fcf0,1e7f0,e1f0,e078,2038,1c,1e,3e,3f,3f,33,31,20"),
        Entry(ReefKind.FISH, ArtView.SIDE, 2.09677f, "1c00,3800,7800,7000,d000,3b800,78c00,68600,1f2700,33ef80,202880,3018c0,7489ef,e03e6f,1edffbe,1fd81fe,187007e,38034,38016,1c01e,1a,e,e,6,2"),
        Entry(ReefKind.FISH, ArtView.SIDE, 0.76923f, "f0,1f0,3e0,7e0,fe0,7fe0,7fffc,3ffffe,ffffff,ffffff,1ffffff,1ffffff,1ffffff,1ffffff,ffffff,ffffff,7ffffe,3ffffc,7fff0,3fc0,fc0,7c0,7c0,3c0,1c0"),
        Entry(ReefKind.FISH, ArtView.SIDE, 0.84615f, "3c0,7c0,780,f80,3f80,3ffc0,1ff6f8,3bbbfe,ef3b1e,ec606b,1e1e67b,1a7fefb,103d9d9,187c39b,d86633,cd86ef,79ede6,3eb7fe,7fff0,7fe0,7e0,3e0,3e0,1e0,e0"),
        Entry(ReefKind.FISH, ArtView.SIDE, 2.95455f, "f0007,f6007,1ff80f,1ffc0e,1ffc0e,3ffe1e,0,7fff9e,1fffffe,1fffffe,1fffffe,19ffffe,ffffe,6ffff,3ffef,3f3cf,3f1c7,3ff83,0,37e01,37801,1b800,13800,1800,800"),
        Entry(ReefKind.FISH, ArtView.SIDE, 0.80000f, "78,f8,1f0,3f0,7f0,fff0,7fffe,1fffff,7fffff,ffffff,1ffffff,1ffffff,1ffffff,1ffffff,ffffff,7fffff,3ffffe,1ffffc,3ffc0,7c0,7c0,3c0,3c0,1c0,1c0"),
        Entry(ReefKind.FISH, ArtView.SIDE, 1.41304f, "7800,1fc00,1fe00,3fe00,fff06,3ffe0f,7fff1f,ffdf9f,fbffff,1ffefff,1ffefff,1ffefff,1ffeffe,1ffefff,1ffff7f,fbff7f,fbff7f,7bffdf,3fefc7,1fef83,7ff00,7e00,7e00,3e00,400")
    )
}
