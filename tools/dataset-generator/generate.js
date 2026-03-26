import spectral from 'spectral.js';
import { writeFileSync } from 'fs';

// ── Palette definitions (mirroring the app's palettes) ──────────────

const palettes = {
  primary: {
    white:  '#FFFFFF',
    black:  '#101010',
    red:    '#E53935',
    yellow: '#FDD835',
    blue:   '#283593',
  },
  modern: {
    white:   '#FFFFFF',
    black:   '#101010',
    cyan:    '#00AEEF',
    magenta: '#EC008C',
    yellow:  '#FFF200',
  },
  acrylics: {
    white:      '#FFFFFF',
    black:      '#18191A',
    red:        '#D72828',
    yellow:     '#F8C300',
    blue:       '#1B3481',
    green:      '#005A3B',
    burntSienna:'#6F3B28',
    burntUmber: '#402922',
    yellowLight:'#F5D130',
    orange:     '#ED6B23',
    purple:     '#442A5C',
    cerulean:   '#006EB8',
  },
  oils: {
    white:       '#FFFFFF',
    black:       '#151515',
    crimson:     '#8D0001',
    yellow:      '#F7E309',
    phthaloBlue: '#000F89',
    phthaloGreen:'#107463',
    yellowOchre: '#C6781A',
    burntSienna: '#6A3D1F',
    vanDykeBrown:'#4E342E',
    darkSienna:  '#5C2C16',
    brightRed:   '#D52924',
    prussianBlue:'#1C2D5A',
    sapGreen:    '#509B45',
  },
  watercolors: {
    white:      '#FFFFFF',
    black:      '#141518',
    lemonYellow:'#FBE42E',
    cadYellow:  '#F7B511',
    redPale:    '#EA3522',
    crimson:    '#9E1F30',
    ultramarine:'#243B71',
    cerulean:   '#006199',
    viridian:   '#00664B',
    yellowOchre:'#C29033',
    burntSienna:'#6C3922',
    purple:     '#4B235E',
  },
  miniatures: {
    white:  '#FFFFFF',
    black:  '#231F20',
    red:    '#9A1115',
    yellow: '#FDB825',
    blue:   '#0D407F',
    green:  '#00401F',
    brown:  '#640909',
    sand:   '#9F9174',
    purple: '#3D3354',
    gunmetal:'#888D8F',
    gold:   '#C39E81',
    orange: '#EE3823',
  },
  industrial: {
    white:    '#F1F0EA',
    black:    '#0A0A0A',
    red:      '#CC0605',
    yellow:   '#F2A900',
    blue:     '#004F7C',
    green:    '#008754',
    orange:   '#E25303',
    greyA:    '#8D9295',
    ochreBrown:'#9C6B30',
    pigeonBlue:'#6C7C98',
    stoneGrey: '#8B8C89',
    anthracite:'#383E42',
  },
};

// Extra digital / pure colors not in any palette
const extraColors = {
  pureRed:     '#FF0000',
  pureGreen:   '#00FF00',
  pureBlue:    '#0000FF',
  pureYellow:  '#FFFF00',
  pureCyan:    '#00FFFF',
  pureMagenta: '#FF00FF',
  midGray:     '#808080',
};

// ── Color utilities ─────────────────────────────────────────────────

function hexToRgb(hex) {
  const h = hex.replace('#', '');
  return [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16)];
}

function rgbToHex(r, g, b) {
  return '#' + [r, g, b].map(c => Math.round(Math.max(0, Math.min(255, c))).toString(16).padStart(2, '0')).join('').toUpperCase();
}

function rgbToHsl(r, g, b) {
  r /= 255; g /= 255; b /= 255;
  const max = Math.max(r, g, b), min = Math.min(r, g, b);
  const l = (max + min) / 2;
  if (max === min) return [0, 0, l];
  const d = max - min;
  const s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
  let h;
  if (max === r) h = ((g - b) / d + (g < b ? 6 : 0)) / 6;
  else if (max === g) h = ((b - r) / d + 2) / 6;
  else h = ((r - g) / d + 4) / 6;
  return [h * 360, s, l];
}

function hslToRgb(h, s, l) {
  h /= 360;
  if (s === 0) { const v = Math.round(l * 255); return [v, v, v]; }
  const hue2rgb = (p, q, t) => {
    if (t < 0) t += 1; if (t > 1) t -= 1;
    if (t < 1/6) return p + (q - p) * 6 * t;
    if (t < 1/2) return q;
    if (t < 2/3) return p + (q - p) * (2/3 - t) * 6;
    return p;
  };
  const q = l < 0.5 ? l * (1 + s) : l + s - l * s;
  const p = 2 * l - q;
  return [
    Math.round(hue2rgb(p, q, h + 1/3) * 255),
    Math.round(hue2rgb(p, q, h) * 255),
    Math.round(hue2rgb(p, q, h - 1/3) * 255),
  ];
}

/**
 * Detect if a mix of two colors is a "red+blue" type pair that produces
 * a too-dark purple in physical models. If so, return a brightened target.
 *
 * Strategy: take the Spectral.js result's hue, but boost lightness and
 * saturation to match artistic expectations. We blend between the physical
 * result and a brightened version weighted by how "purple-problematic" the
 * pair is.
 */
function isRedBluePair(hex1, hex2) {
  const [r1, g1, b1] = hexToRgb(hex1);
  const [r2, g2, b2] = hexToRgb(hex2);

  // Check if one color is red-dominant and the other is blue-dominant
  const isReddish = (r, g, b) => r > g * 1.3 && r > b * 1.2 && r > 60;
  const isBluish = (r, g, b) => b > g && b > r * 0.8 && b > 40;

  return (isReddish(r1, g1, b1) && isBluish(r2, g2, b2)) ||
         (isReddish(r2, g2, b2) && isBluish(r1, g1, b1));
}

function brightenPurple(spectralHex) {
  const [r, g, b] = hexToRgb(spectralHex);
  const [h, s, l] = rgbToHsl(r, g, b);

  // Only adjust if the result is in the purple/red-purple hue range and dark
  if (l > 0.35) return spectralHex; // Already bright enough

  // Boost lightness: bring dark purples up to a visible range
  // Target lightness: blend between current and 0.30-0.35
  const targetL = Math.max(l, 0.22 + (0.35 - 0.22) * Math.min(s * 2, 1));

  // Boost saturation: prevent muddy grays
  const targetS = Math.max(s, 0.30);

  const [nr, ng, nb] = hslToRgb(h, targetS, targetL);
  return rgbToHex(nr, ng, nb);
}

// ── Sample generation ───────────────────────────────────────────────

const samples = [];

function addSample(hex1, hex2, category, paletteName, label) {
  const c1 = new spectral.Color(hex1);
  const c2 = new spectral.Color(hex2);
  const mixed = spectral.mix([c1, 0.5], [c2, 0.5]);
  let target = mixed.toString().toUpperCase();

  // Adjust red+blue pairs that produce too-dark purples
  if (isRedBluePair(hex1, hex2)) {
    target = brightenPurple(target);
  }

  samples.push({
    color1: hex1.toUpperCase(),
    color2: hex2.toUpperCase(),
    target,
    category,
    palette: paletteName,
    label,
  });
}

function addIdentity(hex, paletteName, label) {
  samples.push({
    color1: hex.toUpperCase(),
    color2: null,
    target: hex.toUpperCase(),
    category: 'identity',
    palette: paletteName,
    label,
  });
}

// 1. Identity round-trips: every unique color
const allUniqueColors = new Set();
for (const [palName, colors] of Object.entries(palettes)) {
  for (const [name, hex] of Object.entries(colors)) {
    if (!allUniqueColors.has(hex.toUpperCase())) {
      allUniqueColors.add(hex.toUpperCase());
      addIdentity(hex, palName, name);
    }
  }
}
for (const [name, hex] of Object.entries(extraColors)) {
  if (!allUniqueColors.has(hex.toUpperCase())) {
    allUniqueColors.add(hex.toUpperCase());
    addIdentity(hex, 'extra', name);
  }
}

// 2. Within each palette: all unique chromatic pairs + white/black tinting
for (const [palName, colors] of Object.entries(palettes)) {
  const entries = Object.entries(colors);
  const whiteEntry = entries.find(([n]) => n === 'white');
  const blackEntry = entries.find(([n]) => n === 'black');
  const chromaticEntries = entries.filter(([n]) => n !== 'white' && n !== 'black');

  // All chromatic pairs
  for (let i = 0; i < chromaticEntries.length; i++) {
    for (let j = i + 1; j < chromaticEntries.length; j++) {
      const [n1, h1] = chromaticEntries[i];
      const [n2, h2] = chromaticEntries[j];
      addSample(h1, h2, 'chromatic', palName, `${n1}+${n2}`);
    }
  }

  // White tinting: each chromatic color + white
  if (whiteEntry) {
    for (const [name, hex] of chromaticEntries) {
      addSample(hex, whiteEntry[1], 'white_tint', palName, `${name}+white`);
    }
  }

  // Black shading: each chromatic color + black
  if (blackEntry) {
    for (const [name, hex] of chromaticEntries) {
      addSample(hex, blackEntry[1], 'black_shade', palName, `${name}+black`);
    }
  }

  // White + black neutral
  if (whiteEntry && blackEntry) {
    addSample(whiteEntry[1], blackEntry[1], 'neutral', palName, 'white+black');
  }
}

// 3. Extra digital/pure color pairs
const extraEntries = Object.entries(extraColors);
for (let i = 0; i < extraEntries.length; i++) {
  for (let j = i + 1; j < extraEntries.length; j++) {
    const [n1, h1] = extraEntries[i];
    const [n2, h2] = extraEntries[j];
    addSample(h1, h2, 'chromatic', 'extra', `${n1}+${n2}`);
  }
}

// 4. Systematic cross-palette pairs
//    For each pair of palettes, mix all "key" chromatic colors between them.
//    Key colors are tagged by role (red-like, blue-like, yellow-like, green-like, etc.)
const paletteKeyColors = {
  primary:     { red: 'red', blue: 'blue', yellow: 'yellow' },
  modern:      { cyan: 'cyan', magenta: 'magenta', yellow: 'yellow' },
  acrylics:    { red: 'red', blue: 'blue', yellow: 'yellow', green: 'green', orange: 'orange', cerulean: 'cerulean' },
  oils:        { red: 'brightRed', crimson: 'crimson', blue: 'phthaloBlue', yellow: 'yellow', green: 'phthaloGreen', prussian: 'prussianBlue' },
  watercolors: { red: 'redPale', crimson: 'crimson', blue: 'ultramarine', yellow: 'lemonYellow', cerulean: 'cerulean', green: 'viridian' },
  miniatures:  { red: 'red', blue: 'blue', yellow: 'yellow', green: 'green', orange: 'orange' },
  industrial:  { red: 'red', blue: 'blue', yellow: 'yellow', green: 'green', orange: 'orange' },
};

const palNames = Object.keys(paletteKeyColors);
const crossPaletteSeen = new Set();

for (let pi = 0; pi < palNames.length; pi++) {
  for (let pj = pi + 1; pj < palNames.length; pj++) {
    const pal1 = palNames[pi];
    const pal2 = palNames[pj];
    const keys1 = Object.entries(paletteKeyColors[pal1]);
    const keys2 = Object.entries(paletteKeyColors[pal2]);

    for (const [role1, name1] of keys1) {
      for (const [role2, name2] of keys2) {
        // Skip same-role pairs (red+red is not interesting cross-palette)
        if (role1 === role2) continue;

        const hex1 = palettes[pal1][name1];
        const hex2 = palettes[pal2][name2];

        // Deduplicate by sorted hex pair
        const key = [hex1, hex2].sort().join('|');
        if (crossPaletteSeen.has(key)) continue;
        crossPaletteSeen.add(key);

        addSample(hex1, hex2, 'cross_palette', `${pal1}×${pal2}`, `${name1}+${name2}`);
      }
    }
  }
}

// 5. Three-color mixes (equal 1:1:1)
function addThreeColorSample(hex1, hex2, hex3, paletteName, label) {
  const c1 = new spectral.Color(hex1);
  const c2 = new spectral.Color(hex2);
  const c3 = new spectral.Color(hex3);
  const mixed = spectral.mix([c1, 1/3], [c2, 1/3], [c3, 1/3]);
  const target = mixed.toString().toUpperCase();

  samples.push({
    color1: hex1.toUpperCase(),
    color2: hex2.toUpperCase(),
    color3: hex3.toUpperCase(),
    target,
    category: 'three_color',
    palette: paletteName,
    label,
  });
}

const threeColorSets = [
  ['primary', 'red', 'yellow', 'blue'],
  ['acrylics', 'red', 'yellow', 'blue'],
  ['oils', 'brightRed', 'yellow', 'phthaloBlue'],
  ['oils', 'crimson', 'yellow', 'phthaloBlue'],
  ['watercolors', 'redPale', 'lemonYellow', 'ultramarine'],
  ['watercolors', 'crimson', 'cadYellow', 'ultramarine'],
  ['miniatures', 'red', 'yellow', 'blue'],
  ['industrial', 'red', 'yellow', 'blue'],
  ['primary', 'red', 'blue', 'white'],
  ['primary', 'red', 'yellow', 'white'],
  ['primary', 'blue', 'yellow', 'white'],
  ['acrylics', 'red', 'blue', 'white'],
  ['oils', 'crimson', 'phthaloBlue', 'white'],
  ['acrylics', 'red', 'yellow', 'white'],
  ['watercolors', 'redPale', 'ultramarine', 'white'],
  ['miniatures', 'red', 'blue', 'white'],
  ['industrial', 'red', 'blue', 'white'],
  ['oils', 'brightRed', 'phthaloBlue', 'white'],
];
for (const [pal, n1, n2, n3] of threeColorSets) {
  addThreeColorSample(palettes[pal][n1], palettes[pal][n2], palettes[pal][n3], pal, `${n1}+${n2}+${n3}`);
}

// ── Output statistics ───────────────────────────────────────────────

const categories = {};
let adjustedCount = 0;
for (const s of samples) {
  categories[s.category] = (categories[s.category] || 0) + 1;
}

// Count adjusted purples
for (const s of samples) {
  if (s.color2 && isRedBluePair(s.color1, s.color2)) {
    const c1 = new spectral.Color(s.color1);
    const c2 = new spectral.Color(s.color2);
    const orig = spectral.mix([c1, 0.5], [c2, 0.5]).toString().toUpperCase();
    if (orig !== s.target) adjustedCount++;
  }
}

console.error('Dataset statistics:');
for (const [cat, count] of Object.entries(categories).sort()) {
  console.error(`  ${cat}: ${count}`);
}
console.error(`  TOTAL: ${samples.length}`);
console.error(`  purple-adjusted: ${adjustedCount}`);

// Log a few purple adjustments for review
console.error('\nPurple adjustments (sample):');
for (const s of samples) {
  if (s.color2 && isRedBluePair(s.color1, s.color2)) {
    const c1 = new spectral.Color(s.color1);
    const c2 = new spectral.Color(s.color2);
    const orig = spectral.mix([c1, 0.5], [c2, 0.5]).toString().toUpperCase();
    if (orig !== s.target) {
      console.error(`  ${s.label} (${s.palette}): ${orig} -> ${s.target}`);
    }
  }
}

// ── Generate Kotlin output ──────────────────────────────────────────

let kt = `package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color

/**
 * Ground-truth mixing dataset generated from Spectral.js (MIT licensed),
 * with artistic adjustments for red+blue purple pairs.
 *
 * Each sample represents an equal-parts (1:1 or 1:1:1) mix of input colors
 * with the expected output color produced by a calibrated spectral mixer
 * based on Kubelka-Munk theory with measured pigment basis functions.
 *
 * Purple targets (red+blue pairs) have been brightened to match artistic
 * expectations, as strict physical models produce overly dark results.
 *
 * Generated: ${new Date().toISOString().split('T')[0]}
 * Generator: tools/dataset-generator/generate.js
 * Reference: Spectral.js v3.0.0 by Ronald van Wijnen (MIT)
 */
object GroundTruthDataset {

    data class MixSample(
        val inputs: List<Color>,
        val target: Color,
        val category: String,
        val palette: String,
        val label: String,
    )

    val samples: List<MixSample> = listOf(
`;

for (const s of samples) {
  const inputs = s.color3
    ? `listOf(Color(0xFF${s.color1.slice(1)}), Color(0xFF${s.color2.slice(1)}), Color(0xFF${s.color3.slice(1)}))`
    : s.color2
    ? `listOf(Color(0xFF${s.color1.slice(1)}), Color(0xFF${s.color2.slice(1)}))`
    : `listOf(Color(0xFF${s.color1.slice(1)}))`;
  const target = `Color(0xFF${s.target.slice(1)})`;
  kt += `        MixSample(${inputs}, ${target}, "${s.category}", "${s.palette}", "${s.label}"),\n`;
}

kt += `    )
}
`;

const outPath = '../../composeApp/src/commonTest/kotlin/io/github/rtarik/pcm/mixing/GroundTruthDataset.kt';
writeFileSync(outPath, kt);
console.error(`\nWrote ${outPath}`);
