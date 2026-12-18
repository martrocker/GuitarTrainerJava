package com.guitartrainer.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MusicTheory {

    public static final String[] ABC = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
    public static final String[] ES = {"Do", "Do#", "Re", "Re#", "Mi", "Fa", "Fa#", "Sol", "Sol#", "La", "La#", "Si"};

    public static final int[] OPEN = {40, 45, 50, 55, 59, 64}; // 6th (E2) to 1st (E4)
    public static final int FR = 21;
    public static final int W = 5;

    public static final class ScaleDef {
        public final String name;
        public final int[] intervals;
        public final String group;

        public ScaleDef(String name, int[] intervals, String group) {
            this.name = name;
            this.intervals = intervals;
            this.group = group;
        }
    }

    public static final class ChordDef {
        public final String name;
        public final int[] intervals;

        public ChordDef(String name, int[] intervals) {
            this.name = name;
            this.intervals = intervals;
        }
    }

    public static final class StyleDef {
        public final String name;
        public final int lowStr;
        public final int highStr;
        public final boolean turnTop;
        public final int defaultSub;
        public final String desc;

        public StyleDef(String name, int lowStr, int highStr, boolean turnTop, int defaultSub, String desc) {
            this.name = name;
            this.lowStr = lowStr;
            this.highStr = highStr;
            this.turnTop = turnTop;
            this.defaultSub = defaultSub;
            this.desc = desc;
        }
    }

    public static final class ChordStep {
        public final int offset;
        public final String quality;

        public ChordStep(int offset, String quality) {
            this.offset = offset;
            this.quality = quality;
        }
    }

    public static final class ProgDef {
        public final String name;
        public final ChordStep[] chords;
        public final int recScale;
        public final String group;

        public ProgDef(String name, ChordStep[] chords, int recScale, String group) {
            this.name = name;
            this.chords = chords;
            this.recScale = recScale;
            this.group = group;
        }
    }

    public static final class NotePos {
        public final int stringIdx; // 0=6th ... 5=1st
        public final int fret;
        public final int midi;
        public int finger; // 1..4 or 0
        public String pick; // "D", "U", "h", "p", or null

        public NotePos(int stringIdx, int fret, int midi) {
            this.stringIdx = stringIdx;
            this.fret = fret;
            this.midi = midi;
        }

        public NotePos withPick(String p) {
            NotePos copy = new NotePos(stringIdx, fret, midi);
            copy.finger = this.finger;
            copy.pick = p;
            return copy;
        }
    }

    public static final class Pattern {
        public final int s;       // degree index (full 6-str) or loStr (3-str octave)
        public final int j;       // octave shift
        public final List<NotePos> notes;
        public final int minF;
        public final int maxF;
        public final int minStr;
        public final int maxStr;
        public final boolean octave3Str;

        public Pattern(int s, int j, List<NotePos> notes, int minF, int maxF,
                       int minStr, int maxStr, boolean octave3Str) {
            this.s = s;
            this.j = j;
            this.notes = notes;
            this.minF = minF;
            this.maxF = maxF;
            this.minStr = minStr;
            this.maxStr = maxStr;
            this.octave3Str = octave3Str;
        }
    }

    public static final class Bundle {
        public final List<NotePos> list;
        public final List<NotePos> seq;
        public final Pattern pattern; // nullable
        public final int upLen;
        public final int[] iv;
        public final int root;
        public final String modeLabel; // nullable

        public Bundle(List<NotePos> list, List<NotePos> seq, Pattern pattern, int upLen,
                      int[] iv, int root, String modeLabel) {
            this.list = list;
            this.seq = seq;
            this.pattern = pattern;
            this.upLen = upLen;
            this.iv = iv;
            this.root = root;
            this.modeLabel = modeLabel;
        }
    }

    public static final class ProgBuild {
        public final List<Bundle> bundles = new ArrayList<>();
        public final List<int[]> voicings = new ArrayList<>();
        public final List<String> names = new ArrayList<>();
        public final List<Integer> roots = new ArrayList<>();
    }

    public static final ScaleDef[] SCALES = {
            new ScaleDef("Mayor (Jónica)", new int[]{0, 2, 4, 5, 7, 9, 11}, "Modos de la escala mayor"),
            new ScaleDef("Dórica", new int[]{0, 2, 3, 5, 7, 9, 10}, "Modos de la escala mayor"),
            new ScaleDef("Frigia", new int[]{0, 1, 3, 5, 7, 8, 10}, "Modos de la escala mayor"),
            new ScaleDef("Lidia", new int[]{0, 2, 4, 6, 7, 9, 11}, "Modos de la escala mayor"),
            new ScaleDef("Mixolidia", new int[]{0, 2, 4, 5, 7, 9, 10}, "Modos de la escala mayor"),
            new ScaleDef("Menor natural (Eólica)", new int[]{0, 2, 3, 5, 7, 8, 10}, "Modos de la escala mayor"),
            new ScaleDef("Locria", new int[]{0, 1, 3, 5, 6, 8, 10}, "Modos de la escala mayor"),
            new ScaleDef("Menor armónica", new int[]{0, 2, 3, 5, 7, 8, 11}, "Menor armónica"),
            new ScaleDef("Menor melódica", new int[]{0, 2, 3, 5, 7, 9, 11}, "Modos de la menor melódica"),
            new ScaleDef("Dórica b2", new int[]{0, 1, 3, 5, 7, 9, 10}, "Modos de la menor melódica"),
            new ScaleDef("Lidia #5", new int[]{0, 2, 4, 6, 8, 9, 11}, "Modos de la menor melódica"),
            new ScaleDef("Lidia b7", new int[]{0, 2, 4, 6, 7, 9, 10}, "Modos de la menor melódica"),
            new ScaleDef("Mixolidia b6", new int[]{0, 2, 4, 5, 7, 8, 10}, "Modos de la menor melódica"),
            new ScaleDef("Eólica b5", new int[]{0, 2, 3, 5, 6, 8, 10}, "Modos de la menor melódica"),
            new ScaleDef("Super Locria (alterada)", new int[]{0, 1, 3, 4, 6, 8, 10}, "Modos de la menor melódica"),
            new ScaleDef("Semitono–tono", new int[]{0, 1, 3, 4, 6, 7, 9, 10}, "Disminuida simétrica"),
            new ScaleDef("Tono–semitono", new int[]{0, 2, 3, 5, 6, 8, 9, 11}, "Disminuida simétrica"),
            new ScaleDef("Pentatónica menor", new int[]{0, 3, 5, 7, 10}, "Otras"),
            new ScaleDef("Pentatónica mayor", new int[]{0, 2, 4, 7, 9}, "Otras"),
            new ScaleDef("Blues", new int[]{0, 3, 5, 6, 7, 10}, "Otras")
    };

    public static final ChordDef[] CHORDS = {
            new ChordDef("Mayor", new int[]{0, 4, 7}),
            new ChordDef("Menor", new int[]{0, 3, 7}),
            new ChordDef("Dominante 7", new int[]{0, 4, 7, 10}),
            new ChordDef("Mayor 7", new int[]{0, 4, 7, 11}),
            new ChordDef("Menor 7", new int[]{0, 3, 7, 10}),
            new ChordDef("Menor 7b5 (semidisminuido)", new int[]{0, 3, 6, 10}),
            new ChordDef("Disminuido 7", new int[]{0, 3, 6, 9}),
            new ChordDef("Aumentado", new int[]{0, 4, 8}),
            new ChordDef("Menor con 7ª mayor", new int[]{0, 3, 7, 11})
    };

    public static final StyleDef[] STYLES = {
            new StyleDef("Sweep 3 cuerdas (inicio)", 3, 5, false, 2, "Cuerdas 3, 2 y 1. Una nota por cuerda y un solo barrido de púa."),
            new StyleDef("Sweep 4 cuerdas", 2, 5, false, 2, "Cuerdas 4 a 1. Misma idea con un barrido más largo."),
            new StyleDef("Sweep 5 cuerdas clásico", 1, 5, false, 3, "Cuerdas 5 a 1, la base del estilo neoclásico. Sube con púa abajo y baja con púa arriba."),
            new StyleDef("Neoclásico 5 cuerdas + giro", 1, 5, true, 4, "Arriba haces hammer-on y pull-off antes de bajar. Es el recurso típico de Malmsteen y Becker."),
            new StyleDef("Becker 6 cuerdas + giro", 0, 5, true, 4, "Las 6 cuerdas con giro arriba. Prueba con Menor, Disminuido 7 o Mayor 7."),
            new StyleDef("Sweep 6 cuerdas", 0, 5, false, 3, "Barrido completo de la 6ª a la 1ª, sin giro."),
            new StyleDef("Arpegio por posición", -1, 5, false, 2, "Todas las notas del acorde dentro de 5 trastes, sin barrido. Sube y baja con púa alterna.")
    };

    public static final Map<String, int[]> QUALITY_IV = new HashMap<>();
    public static final Map<String, String> QUALITY_SUFFIX = new HashMap<>();

    static {
        QUALITY_IV.put("M", new int[]{0, 4, 7});
        QUALITY_IV.put("m", new int[]{0, 3, 7});
        QUALITY_IV.put("7", new int[]{0, 4, 7, 10});
        QUALITY_IV.put("M7", new int[]{0, 4, 7, 11});
        QUALITY_IV.put("m7", new int[]{0, 3, 7, 10});
        QUALITY_IV.put("hd", new int[]{0, 3, 6, 10});
        QUALITY_IV.put("o", new int[]{0, 3, 6});

        QUALITY_SUFFIX.put("M", "");
        QUALITY_SUFFIX.put("m", "m");
        QUALITY_SUFFIX.put("7", "7");
        QUALITY_SUFFIX.put("M7", "maj7");
        QUALITY_SUFFIX.put("m7", "m7");
        QUALITY_SUFFIX.put("hd", "m7b5");
        QUALITY_SUFFIX.put("o", "dim");
    }

    private static ChordStep cs(int o, String q) {
        return new ChordStep(o, q);
    }

    public static final ProgDef[] PROGRESSIONS = {
            new ProgDef("I – IV – V – I", new ChordStep[]{cs(0, "M"), cs(5, "M"), cs(7, "M"), cs(0, "M")}, 0, "Tonalidad mayor"),
            new ProgDef("I – V – vi – IV (pop)", new ChordStep[]{cs(0, "M"), cs(7, "M"), cs(9, "m"), cs(5, "M")}, 0, "Tonalidad mayor"),
            new ProgDef("vi – IV – I – V", new ChordStep[]{cs(9, "m"), cs(5, "M"), cs(0, "M"), cs(7, "M")}, 0, "Tonalidad mayor"),
            new ProgDef("I – vi – IV – V (años 50)", new ChordStep[]{cs(0, "M"), cs(9, "m"), cs(5, "M"), cs(7, "M")}, 0, "Tonalidad mayor"),
            new ProgDef("I – IV – V – IV (rock)", new ChordStep[]{cs(0, "M"), cs(5, "M"), cs(7, "M"), cs(5, "M")}, 0, "Tonalidad mayor"),
            new ProgDef("I – bVII – IV – I (rock mixolidio)", new ChordStep[]{cs(0, "M"), cs(10, "M"), cs(5, "M"), cs(0, "M")}, 4, "Tonalidad mayor"),
            new ProgDef("Canon de Pachelbel", new ChordStep[]{cs(0, "M"), cs(7, "M"), cs(9, "m"), cs(4, "m"), cs(5, "M"), cs(0, "M"), cs(5, "M"), cs(7, "M")}, 0, "Tonalidad mayor"),
            new ProgDef("Círculo de quintas diatónico", new ChordStep[]{cs(0, "M"), cs(5, "M"), cs(11, "o"), cs(4, "m"), cs(9, "m"), cs(2, "m"), cs(7, "M"), cs(0, "M")}, 0, "Tonalidad mayor"),
            new ProgDef("ii – V – I (jazz)", new ChordStep[]{cs(2, "m7"), cs(7, "7"), cs(0, "M7"), cs(0, "M7")}, 0, "Tonalidad mayor"),
            new ProgDef("I – vi – ii – V (jazz)", new ChordStep[]{cs(0, "M7"), cs(9, "m7"), cs(2, "m7"), cs(7, "7")}, 0, "Tonalidad mayor"),
            new ProgDef("Blues de 12 compases", new ChordStep[]{cs(0, "7"), cs(0, "7"), cs(0, "7"), cs(0, "7"), cs(5, "7"), cs(5, "7"), cs(0, "7"), cs(0, "7"), cs(7, "7"), cs(5, "7"), cs(0, "7"), cs(7, "7")}, 19, "Blues"),
            new ProgDef("Blues menor de 12 compases", new ChordStep[]{cs(0, "m7"), cs(0, "m7"), cs(0, "m7"), cs(0, "m7"), cs(5, "m7"), cs(5, "m7"), cs(0, "m7"), cs(0, "m7"), cs(8, "7"), cs(7, "7"), cs(0, "m7"), cs(7, "7")}, 19, "Blues"),
            new ProgDef("i – VII – VI – V (andaluza)", new ChordStep[]{cs(0, "m"), cs(10, "M"), cs(8, "M"), cs(7, "M")}, 5, "Tonalidad menor"),
            new ProgDef("i – VI – III – VII", new ChordStep[]{cs(0, "m"), cs(8, "M"), cs(3, "M"), cs(10, "M")}, 5, "Tonalidad menor"),
            new ProgDef("i – iv – VII – III (menor rock)", new ChordStep[]{cs(0, "m"), cs(5, "m"), cs(10, "M"), cs(3, "M")}, 5, "Tonalidad menor"),
            new ProgDef("i – iv – V – i (menor clásica)", new ChordStep[]{cs(0, "m"), cs(5, "m"), cs(7, "7"), cs(0, "m")}, 7, "Tonalidad menor"),
            new ProgDef("ii° – V – i (jazz menor)", new ChordStep[]{cs(2, "hd"), cs(7, "7"), cs(0, "m7"), cs(0, "m7")}, 7, "Tonalidad menor")
    };

    public static int mod12(int m) {
        return ((m % 12) + 12) % 12;
    }

    public static String noteName(int midi, boolean spanish) {
        return (spanish ? ES : ABC)[mod12(midi)];
    }

    public static String detectModeName(int[] iv) {
        for (ScaleDef sc : SCALES) {
            if (Arrays.equals(sc.intervals, iv)) {
                return sc.name;
            }
        }
        return "Modo";
    }

    public static String pickArrow(String p) {
        if (p == null) return "";
        switch (p) {
            case "D": return "↓";
            case "U": return "↑";
            case "h": return "h ";
            case "p": return "p ";
            default: return "";
        }
    }

    public static String pickLabel(String p) {
        if (p == null) return "";
        switch (p) {
            case "D": return "púa ↓";
            case "U": return "púa ↑";
            case "h": return "hammer-on";
            case "p": return "pull-off";
            default: return "";
        }
    }

    public static boolean contains(int[] arr, int val) {
        for (int v : arr) {
            if (v == val) return true;
        }
        return false;
    }

    public static int indexOf(int[] arr, int val) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] == val) return i;
        }
        return -1;
    }

    private static int off(int[] iv, int d) {
        return 12 * (d / iv.length) + iv[d % iv.length];
    }

    private static int finger(int[] g, int k) {
        int n = g.length;
        if (n == 4) return k + 1;
        if (n == 3) {
            int sp = g[2] - g[0];
            if (k == 0) return 1;
            if (k == 2) return sp <= 2 ? 3 : 4;
            return sp <= 2 ? 2 : ((g[1] - g[0] <= g[2] - g[1]) ? 2 : 3);
        }
        return k != 0 ? ((g[1] - g[0] >= 3) ? 4 : (g[1] - g[0] + 1)) : 1;
    }

    // ---------- Full 6-string 3-NPS Patterns ----------

    public static Pattern mkPat(int[] iv, int s, int j, int root) {
        int n = iv.length;
        int np = n >= 8 ? 4 : (n >= 6 ? 3 : 2);
        int f0 = mod12(root + iv[s] - 40) + 12 * j;
        int tb = 40 + f0 - iv[s];
        List<NotePos> notes = new ArrayList<>(6 * np);
        int minF = Integer.MAX_VALUE;
        int maxF = Integer.MIN_VALUE;

        for (int i = 0; i < 6; i++) {
            NotePos[] row = new NotePos[np];
            int[] gs = new int[np];
            for (int k = 0; k < np; k++) {
                int m = tb + off(iv, s + np * i + k);
                int f = m - OPEN[i];
                row[k] = new NotePos(i, f, m);
                gs[k] = f;
                if (f < minF) minF = f;
                if (f > maxF) maxF = f;
            }
            for (int k = 0; k < np; k++) {
                row[k].finger = finger(gs, k);
                notes.add(row[k]);
            }
        }
        return new Pattern(s, j, notes, minF, maxF, 0, 5, false);
    }

    public static List<Pattern> allPats(int[] iv, int root) {
        List<Pattern> out = new ArrayList<>();
        for (int s = 0; s < iv.length; s++) {
            for (int j = -1; j <= 2; j++) {
                Pattern p = mkPat(iv, s, j, root);
                if (p.minF >= 0 && p.maxF <= FR) {
                    out.add(p);
                }
            }
        }
        Collections.sort(out, Comparator.comparingInt(a -> a.minF + a.maxF));
        return out;
    }

    public static int[] defSel(int[] iv, int root) {
        List<Pattern> all = allPats(iv, root);
        Pattern firstS0 = null;
        for (Pattern p : all) {
            if (p.s == 0) {
                if (firstS0 == null) firstS0 = p;
                if (p.minF >= 1) return new int[]{p.s, p.j};
            }
        }
        if (firstS0 != null) return new int[]{firstS0.s, firstS0.j};
        return new int[]{0, 0};
    }

    public static int[] pickAt(int[] iv, int root, int stringIdx, int fret) {
        List<Pattern> all = allPats(iv, root);
        if (all.isEmpty()) return new int[]{0, 0};
        boolean isNote = contains(iv, mod12(OPEN[stringIdx] + fret - root));
        List<Pattern> candidates = new ArrayList<>();
        if (isNote) {
            for (Pattern p : all) {
                for (NotePos x : p.notes) {
                    if (x.stringIdx == stringIdx && x.fret == fret) {
                        candidates.add(p);
                        break;
                    }
                }
            }
        }
        if (candidates.isEmpty()) candidates.addAll(all);
        candidates.sort((a, b) -> {
            double da = Math.abs((a.minF + a.maxF) / 2.0 - fret);
            double db = Math.abs((b.minF + b.maxF) / 2.0 - fret);
            return Double.compare(da, db);
        });
        Pattern best = candidates.get(0);
        return new int[]{best.s, best.j};
    }

    // ---------- Octave-to-Octave (3 adjacent strings) Patterns ----------

    public static Pattern mkOctavePat(int[] iv, int loStr, int octOffset, int root) {
        int clampedLo = Math.max(0, Math.min(3, loStr));
        int f0 = mod12(root - OPEN[clampedLo]) + 12 * octOffset;
        int m0 = OPEN[clampedLo] + f0;

        int n = iv.length;
        int total = n + 1; // root up to octave inclusive
        int[] midis = new int[total];
        for (int i = 0; i < n; i++) {
            midis[i] = m0 + iv[i];
        }
        midis[n] = m0 + 12;

        int[] counts;
        if (n <= 5) counts = new int[]{2, 2, total - 4};
        else if (n == 6) counts = new int[]{2, 3, total - 5};
        else if (n == 7) counts = new int[]{3, 3, total - 6};
        else counts = new int[]{3, 3, total - 6};

        List<NotePos> notes = new ArrayList<>(total);
        int minF = Integer.MAX_VALUE;
        int maxF = Integer.MIN_VALUE;
        int idx = 0;

        for (int sOff = 0; sOff < 3; sOff++) {
            int str = clampedLo + sOff;
            int cnt = Math.max(1, Math.min(counts[sOff], total - idx));
            NotePos[] row = new NotePos[cnt];
            int[] gs = new int[cnt];
            for (int k = 0; k < cnt; k++) {
                int m = midis[idx++];
                int f = m - OPEN[str];
                row[k] = new NotePos(str, f, m);
                gs[k] = f;
                if (f < minF) minF = f;
                if (f > maxF) maxF = f;
            }
            for (int k = 0; k < cnt; k++) {
                row[k].finger = finger(gs, k);
                notes.add(row[k]);
            }
        }
        return new Pattern(clampedLo, octOffset, notes, minF, maxF, clampedLo, clampedLo + 2, true);
    }

    public static List<Pattern> allOctavePats(int[] iv, int root) {
        List<Pattern> out = new ArrayList<>();
        for (int loStr = 0; loStr <= 3; loStr++) {
            for (int oct = 0; oct <= 2; oct++) {
                Pattern p = mkOctavePat(iv, loStr, oct, root);
                if (p.minF >= 0 && p.maxF <= FR) {
                    out.add(p);
                }
            }
        }
        out.sort((a, b) -> {
            int c = Integer.compare(a.minF + a.maxF, b.minF + b.maxF);
            return c != 0 ? c : Integer.compare(a.minStr, b.minStr);
        });
        return out;
    }

    public static int[] defOctaveSel(int[] iv, int root) {
        List<Pattern> all = allOctavePats(iv, root);
        for (Pattern p : all) {
            if (p.minStr == 0 && p.minF >= 1) return new int[]{p.s, p.j};
        }
        for (Pattern p : all) {
            if (p.minF >= 1) return new int[]{p.s, p.j};
        }
        if (!all.isEmpty()) return new int[]{all.get(0).s, all.get(0).j};
        return new int[]{0, 0};
    }

    public static int[] pickOctaveAt(int[] iv, int root, int stringIdx, int fret) {
        List<Pattern> all = allOctavePats(iv, root);
        if (all.isEmpty()) return new int[]{0, 0};
        all.sort((a, b) -> {
            boolean aInStr = stringIdx >= a.minStr && stringIdx <= a.maxStr;
            boolean bInStr = stringIdx >= b.minStr && stringIdx <= b.maxStr;
            double da = Math.abs((a.minF + a.maxF) / 2.0 - fret) + (aInStr ? 0 : 6.0)
                    + Math.abs((a.minStr + a.maxStr) / 2.0 - stringIdx) * 1.5;
            double db = Math.abs((b.minF + b.maxF) / 2.0 - fret) + (bInStr ? 0 : 6.0)
                    + Math.abs((b.minStr + b.maxStr) / 2.0 - stringIdx) * 1.5;
            return Double.compare(da, db);
        });
        Pattern best = all.get(0);
        return new int[]{best.s, best.j};
    }

    private static List<NotePos> upAndDown(List<NotePos> list) {
        List<NotePos> seq = new ArrayList<>(list);
        for (int k = list.size() - 2; k >= 1; k--) {
            seq.add(list.get(k));
        }
        return seq;
    }

    public static Bundle buildScaleBundle(int[] iv, int root, int selS, int selJ, boolean octave3Str) {
        Pattern p = octave3Str ? mkOctavePat(iv, selS, selJ, root) : mkPat(iv, selS, selJ, root);
        return new Bundle(p.notes, upAndDown(p.notes), p, p.notes.size(), iv, root, detectModeName(iv));
    }

    public static Bundle patB(int[] iv, int root, int area, boolean octave3Str) {
        List<Pattern> all = octave3Str ? allOctavePats(iv, root) : allPats(iv, root);
        if (all.isEmpty()) {
            return new Bundle(Collections.emptyList(), Collections.emptyList(), null, 0, iv, root, detectModeName(iv));
        }
        all.sort((a, b) -> {
            double da = Math.abs((a.minF + a.maxF) / 2.0 - area);
            double db = Math.abs((b.minF + b.maxF) / 2.0 - area);
            return Double.compare(da, db);
        });
        Pattern p = all.get(0);
        return new Bundle(p.notes, upAndDown(p.notes), p, p.notes.size(), iv, root, detectModeName(iv));
    }

    /**
     * Picks a pattern that explicitly starts on the chord's tonic (s == 0 for 6-str, or root-anchored 3-str octave),
     * moving across different positions of the fretboard as chords change.
     */
    public static Bundle patTonicPos(int[] iv, int root, int area, boolean octave3Str) {
        if (octave3Str) {
            return patB(iv, root, area, true);
        }
        List<Pattern> all = allPats(iv, root);
        List<Pattern> tonicPats = new ArrayList<>();
        for (Pattern p : all) {
            if (p.s == 0) tonicPats.add(p);
        }
        if (tonicPats.isEmpty()) tonicPats = all;
        if (tonicPats.isEmpty()) {
            return new Bundle(Collections.emptyList(), Collections.emptyList(), null, 0, iv, root, detectModeName(iv));
        }
        tonicPats.sort((a, b) -> {
            double da = Math.abs((a.minF + a.maxF) / 2.0 - area) + (a.minF == 0 ? 1.5 : 0);
            double db = Math.abs((b.minF + b.maxF) / 2.0 - area) + (b.minF == 0 ? 1.5 : 0);
            return Double.compare(da, db);
        });
        Pattern p = tonicPats.get(0);
        return new Bundle(p.notes, upAndDown(p.notes), p, p.notes.size(), iv, root, detectModeName(iv));
    }

    // ---------- Arpeggios & Sweep ----------

    public static int defPos(int root, int lowStr) {
        int r = mod12(root - OPEN[Math.max(0, lowStr)]);
        return r == 0 ? 11 : Math.min(FR - W + 1, r > 1 ? r - 1 : 0);
    }

    public static List<NotePos> sweepNotes(int[] iv, int root, int lo, int hi, int pos) {
        List<NotePos> list = new ArrayList<>();
        int prev = -1;
        for (int i = lo; i <= hi; i++) {
            NotePos q = null;
            boolean[] passes = (i == lo) ? new boolean[]{true, false} : new boolean[]{false};
            for (boolean rootOnly : passes) {
                for (int f = pos; f < pos + W && q == null; f++) {
                    int m = OPEN[i] + f;
                    int d = mod12(m - root);
                    if (m > prev && contains(iv, d) && (!rootOnly || d == 0)) {
                        q = new NotePos(i, f, m);
                    }
                }
                if (q != null) break;
            }
            if (q == null) return null;
            list.add(q);
            prev = q.midi;
        }
        return list;
    }

    public static Bundle buildSweep(int[] iv, StyleDef sty, int root, int pos) {
        List<NotePos> list = sweepNotes(iv, root, sty.lowStr, sty.highStr, pos);
        if (list == null || list.isEmpty()) {
            return new Bundle(Collections.emptyList(), Collections.emptyList(), null, 0, iv, root, null);
        }
        int n = list.size();
        NotePos top = list.get(n - 1);
        NotePos ex = null;
        if (sty.turnTop) {
            for (int f = top.fret + 1; f <= Math.min(FR, top.fret + 4) && ex == null; f++) {
                int m = OPEN[top.stringIdx] + f;
                if (contains(iv, mod12(m - root))) {
                    ex = new NotePos(top.stringIdx, f, m);
                }
            }
        }
        List<NotePos> seq = new ArrayList<>();
        for (NotePos q : list) {
            seq.add(q.withPick("D"));
        }
        if (ex != null) {
            seq.add(ex.withPick("h"));
            seq.add(top.withPick("p"));
        }
        int upLen = seq.size();
        for (int k = n - 2; k >= 1; k--) {
            seq.add(list.get(k).withPick("U"));
        }
        return new Bundle(list, seq, null, upLen, iv, root, null);
    }

    public static Bundle winSeq(int[] iv, int root, int pos) {
        List<NotePos> list = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 6; i++) {
            for (int f = pos; f < pos + W; f++) {
                int m = OPEN[i] + f;
                if (contains(iv, mod12(m - root)) && seen.add(m)) {
                    list.add(new NotePos(i, f, m));
                }
            }
        }
        Collections.sort(list, Comparator.comparingInt(a -> a.midi));
        return new Bundle(list, upAndDown(list), null, list.size(), iv, root, null);
    }

    // ---------- Progressions ----------

    public static int[] voice(int root, int[] iv) {
        int r6 = mod12(root - 40);
        int lo = 0;
        int r = r6;
        if (r6 < 1 || r6 > 8) {
            lo = 1;
            r = mod12(root - 45);
        }
        List<NotePos> notes = sweepNotes(iv, root, lo, 5, Math.max(0, r - 1));
        if (notes != null && !notes.isEmpty()) {
            int[] out = new int[notes.size()];
            for (int i = 0; i < notes.size(); i++) out[i] = notes.get(i).midi;
            return out;
        }
        return new int[]{48 + mod12(root), 55 + mod12(root)};
    }

    private static int[] modalIntervals(int[] iv0, int keyRoot, int chordRoot, String quality) {
        int d = indexOf(iv0, mod12(chordRoot - keyRoot));
        if (d >= 0 && iv0.length >= 5) {
            int[] iv = new int[iv0.length];
            for (int j = 0; j < iv0.length; j++) {
                iv[j] = mod12(iv0[(d + j) % iv0.length] - iv0[d]);
            }
            return iv;
        }
        if ("7".equals(quality)) return SCALES[4].intervals;
        if ("M".equals(quality) || "M7".equals(quality)) return SCALES[0].intervals;
        if ("o".equals(quality) || "hd".equals(quality)) return SCALES[6].intervals;
        return SCALES[1].intervals;
    }

    public static ProgBuild buildProgression(
            int progIdx,
            int root,
            int scaleIdx,
            String pracType,
            int styleIdx,
            int area,
            boolean octave3Str,
            boolean spanish
    ) {
        ProgBuild pb = new ProgBuild();
        ProgDef pr = PROGRESSIONS[progIdx];
        int[] iv0 = SCALES[scaleIdx].intervals;
        int pos = Math.max(0, Math.min(FR - W + 1, area - 2));

        // Base figure locked at `area` for "modo_fijo" (same figure for all chords)
        Bundle fixedBase = patB(iv0, root, area, octave3Str);

        for (ChordStep cs : pr.chords) {
            int cr = (root + cs.offset) % 12;
            int[] civ = QUALITY_IV.get(cs.quality);
            if (civ == null) civ = new int[]{0, 4, 7};
            pb.roots.add(cr);
            pb.names.add(noteName(cr, spanish) + QUALITY_SUFFIX.getOrDefault(cs.quality, ""));
            pb.voicings.add(voice(cr, civ));

            Bundle b;
            if ("arp".equals(pracType)) {
                StyleDef sty = STYLES[styleIdx];
                b = sty.lowStr >= 0 ? buildSweep(civ, sty, cr, pos) : winSeq(civ, cr, pos);
            } else if ("modo_fijo".equals(pracType)) {
                int[] modeIv = modalIntervals(iv0, root, cr, cs.quality);
                String mName = detectModeName(modeIv);
                boolean diatonic = indexOf(iv0, mod12(cr - root)) >= 0;
                if (diatonic && fixedBase.pattern != null && !fixedBase.list.isEmpty()) {
                    // Exact same physical figure on the fretboard, with tonic shifted to chord root `cr`
                    b = new Bundle(fixedBase.list, fixedBase.seq, fixedBase.pattern,
                            fixedBase.upLen, modeIv, cr, mName);
                } else {
                    b = patB(modeIv, cr, area, octave3Str);
                }
            } else if ("modo_pos".equals(pracType)) {
                int[] modeIv = modalIntervals(iv0, root, cr, cs.quality);
                b = patTonicPos(modeIv, cr, area, octave3Str);
            } else {
                // "tono"
                b = patB(iv0, root, area, octave3Str);
            }
            pb.bundles.add(b);
        }
        return pb;
    }

    public static int startIdx(Bundle b, NotePos prevNote, boolean prevUp) {
        if (prevNote == null || b.seq.isEmpty()) return 0;
        int best = 0;
        int bestDist = Integer.MAX_VALUE;
        for (int k = 0; k < b.seq.size(); k++) {
            if ((k < b.upLen) == prevUp) {
                int d = Math.abs(b.seq.get(k).midi - prevNote.midi);
                if (d < bestDist) {
                    bestDist = d;
                    best = k;
                }
            }
        }
        return bestDist == 0 ? (best + 1) % b.seq.size() : best;
    }

    private MusicTheory() {}
}
