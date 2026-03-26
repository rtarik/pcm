import spectral from 'spectral.js';

// Quick test: blue + yellow should make green
const blue = new spectral.Color('#283593');
const yellow = new spectral.Color('#FDD835');
const mixed = spectral.mix([blue, 0.5], [yellow, 0.5]);
console.log('Blue + Yellow =', mixed.toString());

// Red + Blue should make purple
const red = new spectral.Color('#E53935');
const blue2 = new spectral.Color('#283593');
const purple = spectral.mix([red, 0.5], [blue2, 0.5]);
console.log('Red + Blue =', purple.toString());

// Pure digital
const pureRed = new spectral.Color('#FF0000');
const pureBlue = new spectral.Color('#0000FF');
const purePurple = spectral.mix([pureRed, 0.5], [pureBlue, 0.5]);
console.log('Pure Red + Pure Blue =', purePurple.toString());

// White + Black
const white = new spectral.Color('#FFFFFF');
const black = new spectral.Color('#1A1A1A');
const gray = spectral.mix([white, 0.5], [black, 0.5]);
console.log('White + Black =', gray.toString());
