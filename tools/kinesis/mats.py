"""PROJECT FORGE: the materials of the personal equipment. Each is a ramp of a few steps with its own shift in hue, and the way it was made."""
from paint import Mat

MATS = {
    # shared
    'under':   Mat('07090b 0d1013 14181c 1c2126 252b31 2f363d', 0.38, 0.30, deep=0.45),                                      # the inside of a plate
    'rubber':  Mat('08090a 0e1011 151819 1d2122 272c2e 343a3c', 0.36, 0.34, grain='rib', amount=0.07, deep=0.45),
    'weave':   Mat('0a0c0e 111417 191d21 22282d 2d343a 3a434a', 0.40, 0.30, grain='weave', amount=0.05, deep=0.5),
    'steel':   Mat('1c2126 2d343b 424b54 5b6670 7a8690 9ba6af bfc8ce e2e8ea', 0.50, 0.34, gloss=0.07, grain='brushed', amount=0.045),
    'dark':    Mat('0c0f12 14181d 1f252b 2c343c 3d4751 525e69 6d7a85', 0.42, 0.36, gloss=0.05, grain='brushed', amount=0.035),
    'bright':  Mat('4a545d 6b767f 8f9aa2 b2bcc2 ced6da e4eaec f4f8f8 ffffff', 0.55, 0.32, gloss=0.11, edge=0.14),
    # nano: graphite over dark titanium
    'graphite': Mat('0a0c0f 11151a 191e24 232930 2e363e 3b454e 4c5862 667480', 0.44, 0.46, gloss=0.0, grain='cast', amount=0.012, edge=0.20, deep=0.55),
    'titan':   Mat('161c22 232c34 35404a 4a5762 62707c 7e8d98 a2b0b9 cbd6db', 0.46, 0.40, gloss=0.05, grain='brushed', amount=0.035, edge=0.20),
    'green':   Mat('0b4a1c 15802b 2fc24a 62f070 a9ffa6 e6ffe0', 0.52, glow=1),
    'greendim': Mat('06220e 0b3a18 126126 1b8a36 2fc24a', 0.5, 0.1, glow=1),
    # quantum: silver alloy over navy
    'silver':  Mat('59636d 7d8891 a0abb3 bfc9cf d5dde1 e7edef f5f9f9 ffffff', 0.60, 0.36, gloss=0.055, edge=0.16, deep=0.55),
    'cool':    Mat('2c3742 425160 5d6f80 7d90a0 a0b1be c2cfd8 dfe8ec', 0.50, 0.36, gloss=0.09, grain='brushed', amount=0.04, edge=0.18),
    'navy':    Mat('080c16 0e1526 16203a 21304f 304468 466088 6a86ab', 0.40, 0.38, gloss=0.05, edge=0.20),
    'cyan':    Mat('0a5c86 1795c9 45cdf2 93ecff d4faff ffffff', 0.55, glow=1),
    # eclipse: midnight alloy, gold that carries current
    'midnight': Mat('05070f 090d1c 0f1630 182246 24315f 35467c 4f639b 7a8fc0', 0.36, 0.42, gloss=0.07, edge=0.24),
    'gold':    Mat('3a2009 6b400f a86c1d d3983a efc266 ffe3a0 fff6d8', 0.50, 0.40, gloss=0.12, edge=0.18),
    'platinum': Mat('3a3f52 5a617a 838ca5 aab3c6 ccd3df e6eaf1 fbfcff', 0.52, 0.36, gloss=0.10, edge=0.16),
    'void':    Mat('020309 04060e 070a18 0c1126', 0.30, 0.2, deep=0.3),
    'white':   Mat('9fb4ff cfdcff f2f6ff ffffff', 0.55, glow=1),
    # tools: the orange of the electric tools, over steel
    'orange':  Mat('561f05 8a3a09 c05a10 e67d1b f8a039 ffc76c ffe6ac', 0.48, 0.38, gloss=0.03, edge=0.20, deep=0.5),
    'copper':  Mat('3d1a0c 6b3217 9c5127 c77a42 e6a56b f8d0a0', 0.5, 0.36, gloss=0.08, grain='brushed', amount=0.04),
    'iridium': Mat('343b47 525c6b 7a8694 a3aeb8 c8d2d8 e6eef0 fafeff', 0.50, 0.36, gloss=0.12, grain='brushed', amount=0.04, edge=0.18),
    'glass':   Mat('06131a 0b2530 123e4d 1d6175 39909f 84cfd6', 0.40, 0.45, gloss=0.16, edge=0.1),
    'screen':  Mat('04140a 07230f 0c3a18 145a25', 0.45, 0.05, glow=1, deep=0),
    'amber':   Mat('7a3c05 c46f10 f5a524 ffd067 fff0b8', 0.5, glow=1),
    'red':     Mat('5a0f0a 96201a d43d2c f4735a ffb59e', 0.48, 0.34, gloss=0.05, edge=0.2),
    'redglow': Mat('7a1208 cc2a14 ff5a3a ff9c7c ffe0d0', 0.52, glow=1),
    'skin':    Mat('6e4630 94634a b98467 cf9c7f e0b396', 0.55, 0.2),
}
