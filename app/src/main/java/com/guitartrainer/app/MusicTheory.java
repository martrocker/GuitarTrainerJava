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
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII"};

    public static final int[] OPEN = {40, 45, 50, 55, 59, 64}; // 6th (E2) to 1st (E4)
    public static final int FR = 21;
    public static final int W = 5;

    public enum Level {
        BEGINNER(0, "Principiante", "Escalas esenciales, 3 cuerdas, progresiones básicas y tempo lento (60 BPM)."),
        INTERMEDIATE(1, "Intermedio", "Modos de la escala mayor, menor armónica y recorrido diatónico por grados."),
        ADVANCED(2, "Avanzado", "Todos los modos (melódica, disminuida), sweep de 5–6 cuerdas y jazz.");

        public final int id;
        public final String title;
        public final String desc;

        Level(int id, String title, String desc) {
            this.id = id;
            this.title = title;
            this.desc = desc;
        }

        public static Level fromId(int id) {
            if (id == 0) return BEGINNER;
            if (id == 1) return INTERMEDIATE;
            return ADVANCED;
        }
    }

    public static int[] scalesForLevel(Level level) {
        switch (level) {
            case BEGINNER:
                return new int[]{17, 18, 19, 0, 5}; // Pent menor, Pent mayor, Blues, Mayor, Menor
            case INTERMEDIATE:
                return new int[]{0, 1, 2, 3, 4, 5, 6, 7, 17, 18, 19}; // Modos mayores + menor armónica + pent/blues
            default:
                int[] all = new int[SCALES.length];
                for (int i = 0; i < all.length; i++) all[i] = i;
                return all;
        }
    }

    public static int[] chordsForLevel(Level level) {
        switch (level) {
            case BEGINNER:
                return new int[]{0, 1, 2}; // Mayor, Menor, Dom 7
            case INTERMEDIATE:
                return new int[]{0, 1, 2, 3, 4, 5, 6}; // + maj7, m7, m7b5, dim7
            default:
                int[] all = new int[CHORDS.length];
                for (int i = 0; i < all.length; i++) all[i] = i;
                return all;
        }
    }

    public static int[] stylesForLevel(Level level) {
        switch (level) {
            case BEGINNER:
                return new int[]{0, 6}; // Sweep 3 cuerdas, Arpegio por posición
            case INTERMEDIATE:
                return new int[]{0, 1, 2, 6}; // Sweep 3/4/5 cuerdas, por posición
            default:
                int[] all = new int[STYLES.length];
                for (int i = 0; i < all.length; i++) all[i] = i;
                return all;
        }
    }

    public static int[] progsForLevel(Level level) {
        switch (level) {
            case BEGINNER:
                return new int[]{0, 1, 4, 10, 12}; // I-IV-V-I, Pop, Rock, Blues 12, Andaluza
            case INTERMEDIATE:
                return new int[]{0, 1, 2, 3, 4, 5, 6, 8, 10, 11, 12, 13, 14, 15};
            default:
                int[] all = new int[PROGRESSIONS.length];
                for (int i = 0; i < all.length; i++) all[i] = i;
                return all;
        }
    }

    public static final class ScaleDef {
        public final String name;
        public final int[] intervals;
        public final String group;
        public final String usage;

        public ScaleDef(String name, int[] intervals, String group, String usage) {
            this.name = name;
            this.intervals = intervals;
            this.group = group;
            this.usage = usage;
        }
    }

    public static final class ChordDef {
        public final String name;
        public final int[] intervals;
        public final String usage;

        public ChordDef(String name, int[] intervals, String usage) {
            this.name = name;
            this.intervals = intervals;
            this.usage = usage;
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
        public final int[] allowedScales;
        public final String usage;

        public ProgDef(String name, ChordStep[] chords, int recScale, String group,
                       int[] allowedScales, String usage) {
            this.name = name;
            this.chords = chords;
            this.recScale = recScale;
            this.group = group;
            this.allowedScales = allowedScales;
            this.usage = usage;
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
        public final int s;
        public final int j;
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
        public final int avoidSemitone; // -1 if none, else 0..11 offset from chord/scale root
        public final String avoidNoteReason; // nullable

        public Bundle(List<NotePos> list, List<NotePos> seq, Pattern pattern, int upLen,
                      int[] iv, int root, String modeLabel, int avoidSemitone, String avoidNoteReason) {
            this.list = list;
            this.seq = seq;
            this.pattern = pattern;
            this.upLen = upLen;
            this.iv = iv;
            this.root = root;
            this.modeLabel = modeLabel;
            this.avoidSemitone = avoidSemitone;
            this.avoidNoteReason = avoidNoteReason;
        }
    }

    public static final class ProgBuild {
        public final List<Bundle> bundles = new ArrayList<>();
        public final List<int[]> voicings = new ArrayList<>();
        public final List<String> names = new ArrayList<>();
        public final List<Integer> roots = new ArrayList<>();
        public final List<String> qualities = new ArrayList<>();
    }

    public static final ScaleDef[] SCALES = {
            new ScaleDef("Mayor (Jónica)", new int[]{0, 2, 4, 5, 7, 9, 11}, "Modos de la escala mayor",
                    "• Carácter: alegre, estable, luminosa y resuelta.\n• Acordes: Mayor, Maj7, Maj9, add9 (grado I y IV en mayor).\n• Notas objetivo para solos: Tónica, 3ªM (define el modo mayor) y 7ªM.\n• Nota a evitar: 4ª justa (choca con la 3ªM; úsala solo de paso).\n• Contexto: pop, rock, baladas, country y jazz clásico. Empieza y termina frases en la 3ªM o la tónica para sonar melódico."),
            new ScaleDef("Dórica", new int[]{0, 2, 3, 5, 7, 9, 10}, "Modos de la escala mayor",
                    "• Carácter: menor con un giro brillante y sofisticado gracias a su 6ª mayor.\n• Acordes: m, m7, m9, m13 (grado II en mayor o vamps menores).\n• Notas objetivo: 3ªm, 6ªM (la nota mágica del dórico) y 7ªm.\n• Nota a evitar: ninguna grave; la 6ªM suena genial si la resuelves bien.\n• Contexto: funk, rock clásico (Santana, Pink Floyd), blues menor moderno y jazz. Resalta la 6ªM en tiempos fuertes para sonar inmediatamente dórico."),
            new ScaleDef("Frigia", new int[]{0, 1, 3, 5, 7, 8, 10}, "Modos de la escala mayor",
                    "• Carácter: oscura, exótica, española y tensa.\n• Acordes: m, m7, sus4b9 (grado III en mayor o progresión andaluza).\n• Notas objetivo: Tónica, 3ªm y la b2 (semitono por encima de la tónica).\n• Nota a evitar: reposar largo en b2 o b6 si el acorde es estático; resuelve b2→1.\n• Contexto: metal, thrash, flamenco y rock pesado. La tensión cromática b2→1 da riffs y solos agresivos."),
            new ScaleDef("Lidia", new int[]{0, 2, 4, 6, 7, 9, 11}, "Modos de la escala mayor",
                    "• Carácter: soñadora, épica, brillante y flotante.\n• Acordes: Maj7, Maj7#11, add#11 (grado IV en mayor).\n• Notas objetivo: 3ªM, #4 (color lidio) y 7ªM.\n• Nota a evitar: ninguna — la #4 elimina el choque de la escala mayor.\n• Contexto: bandas sonoras, Steve Vai, Joe Satriani y jazz fusión. Mantén la #4 cantando sobre acordes Maj7 para un efecto cinematográfico."),
            new ScaleDef("Mixolidia", new int[]{0, 2, 4, 5, 7, 9, 10}, "Modos de la escala mayor",
                    "• Carácter: mayor con actitud rockera, bluesera y relajada.\n• Acordes: Dominante 7, 9, 13, 7sus4 (grado V en mayor y rock I–bVII–IV).\n• Notas objetivo: 3ªM y 7ªm (definen el sonido dominante).\n• Nota a evitar: 4ª justa (úsalas como nota de paso entre 3ªM y 5ª).\n• Contexto: rock clásico, blues, country, funk y southern rock. En solos de blues mezcla Mixolidia con Pentatónica menor para tensión/resolución."),
            new ScaleDef("Menor natural (Eólica)", new int[]{0, 2, 3, 5, 7, 8, 10}, "Modos de la escala mayor",
                    "• Carácter: melancólica, emotiva, seria y directa.\n• Acordes: m, m7, add9 (grado VI en mayor, tonalidad menor).\n• Notas objetivo: Tónica, 3ªm y 7ªm.\n• Nota a evitar: b6 sobre acordes m/m7 estáticos (úsala como nota de paso hacia la 5ª).\n• Contexto: rock, metal melódico, pop y baladas. Excelente para frases expresivas con bendings en la 2ª→3ªm y la 5ª→b6."),
            new ScaleDef("Locria", new int[]{0, 1, 3, 5, 6, 8, 10}, "Modos de la escala mayor",
                    "• Carácter: muy inestable, oscura y misteriosa.\n• Acordes: m7b5 / semidisminuido (grado VII en mayor o II° en menor).\n• Notas objetivo: 3ªm, b5 (tritono) y 7ªm.\n• Nota a evitar: reposar largo en b2.\n• Contexto: jazz (cadencia ii°–V–i) y riffs de metal extremo. Úsala para generar tensión que luego resuelve al siguiente acorde."),
            new ScaleDef("Menor armónica", new int[]{0, 2, 3, 5, 7, 8, 11}, "Menor armónica",
                    "• Carácter: dramática, clásica y exótica (salto de 2ª aumentada b6→7).\n• Acordes: m(maj7), y el acorde V7 que resuelve a un I menor.\n• Notas objetivo: 7ªM (sensible: tira fuerte hacia la tónica) y 3ªm.\n• Nota a evitar: la 7ªM sobre un acorde m7 normal.\n• Contexto: neoclásico (Malmsteen), flamenco, gypsy jazz y cadencias menores (i–iv–V7–i). Es el arma secreta sobre el dominante V7 en menor."),
            new ScaleDef("Menor melódica", new int[]{0, 2, 3, 5, 7, 9, 11}, "Modos de la menor melódica",
                    "• Carácter: menor elegante, oscura y jazzera (con 6ªM y 7ªM).\n• Acordes: m(maj7), m6, m6/9.\n• Notas objetivo: 3ªm, 6ªM y 7ªM.\n• Nota a evitar: ninguna grave.\n• Contexto: jazz moderno, fusión y solos de alto nivel. También es la escala madre de Lidia b7 y la Alterada."),
            new ScaleDef("Dórica b2", new int[]{0, 1, 3, 5, 7, 9, 10}, "Modos de la menor melódica",
                    "• Carácter: exótica, hipnótica y contemporánea.\n• Acordes: m7b9, sus4b9.\n• Notas objetivo: 3ªm, b2 y 6ªM.\n• Contexto: jazz modal y fusión moderna para dar un color frigio más abierto."),
            new ScaleDef("Lidia #5", new int[]{0, 2, 4, 6, 8, 9, 11}, "Modos de la menor melódica",
                    "• Carácter: luminosa pero irreal y misteriosa.\n• Acordes: Maj7#5.\n• Notas objetivo: 3ªM, #4 y #5.\n• Contexto: jazz moderno, bandas sonoras y progresiones cromáticas."),
            new ScaleDef("Lidia b7", new int[]{0, 2, 4, 6, 7, 9, 10}, "Modos de la menor melódica",
                    "• Carácter: dominante sofisticado sin notas a evitar.\n• Acordes: 7#11, 13#11 (dominantes secundarios que NO resuelven por quinta).\n• Notas objetivo: 3ªM, #4 y 7ªm.\n• Contexto: jazz, fusión y rock progresivo (Frank Zappa, Mike Stern)."),
            new ScaleDef("Mixolidia b6", new int[]{0, 2, 4, 5, 7, 8, 10}, "Modos de la menor melódica",
                    "• Carácter: nostálgica, agridulce y cinematográfica.\n• Acordes: 7b13, V7 en menor.\n• Notas objetivo: 3ªM, b6 y 7ªm.\n• Contexto: bandas sonoras y jazz/fusión sobre dominantes melancólicos."),
            new ScaleDef("Eólica b5", new int[]{0, 2, 3, 5, 6, 8, 10}, "Modos de la menor melódica",
                    "• Carácter: semidisminuida más suave y cantable que la Locria (tiene 9ª natural).\n• Acordes: m7b5 (especialmente grado ii° en jazz menor).\n• Notas objetivo: 3ªm, b5 y 9ª natural.\n• Contexto: estándar en solos de jazz sobre ii°–V–i."),
            new ScaleDef("Super Locria (alterada)", new int[]{0, 1, 3, 4, 6, 8, 10}, "Modos de la menor melódica",
                    "• Carácter: máxima tensión armónica.\n• Acordes: 7alt, 7b9#9, 7#5b9 (dominantes que resuelven fuerte al I).\n• Notas objetivo: 3ªM, 7ªm y alteraciones (b9, #9, b5, #5).\n• Contexto: jazz y fusión. Crea tensión brutal justo antes de caer limpio al acorde tónica."),
            new ScaleDef("Semitono–tono", new int[]{0, 1, 3, 4, 6, 7, 9, 10}, "Disminuida simétrica",
                    "• Carácter: simétrica, angular y cromática.\n• Acordes: 7b9, 7#9, 13b9.\n• Notas objetivo: 3ªM, 7ªm, b9 y #9.\n• Contexto: jazz, fusión y rock virtuoso. Te permite repetir el mismo dibujo cada 3 trastes para crear frases rápidas."),
            new ScaleDef("Tono–semitono", new int[]{0, 2, 3, 5, 6, 8, 9, 11}, "Disminuida simétrica",
                    "• Carácter: simétrica y dramática.\n• Acordes: disminuido 7 (dim7).\n• Notas objetivo: Tónica, 3ªm, b5, bb7.\n• Contexto: sweep neoclásico, jazz y metal para conectar acordes de paso."),
            new ScaleDef("Pentatónica menor", new int[]{0, 3, 5, 7, 10}, "Otras",
                    "• Carácter: potente, directa y rockera — la reina de la improvisación en guitarra.\n• Acordes: m, m7, acordes de 5ª (power chords) y dominantes 7 en blues.\n• Notas objetivo: Tónica, 3ªm (haz micro-bend hacia la 3ªM en blues) y 7ªm.\n• Nota a evitar: ninguna — sus 5 notas siempre suenan bien.\n• Contexto: rock, blues, pop, funk y metal. Úsala como base y añade color con la escala completa cuando te sientas cómodo."),
            new ScaleDef("Pentatónica mayor", new int[]{0, 2, 4, 7, 9}, "Otras",
                    "• Carácter: dulce, abierta, cantable y optimista.\n• Acordes: Mayor, Maj7, 6 y dominantes 7 en country/rock.\n• Notas objetivo: Tónica, 3ªM y 6ªM.\n• Nota a evitar: ninguna — sin disonancias.\n• Contexto: country, rock sureño, pop y solos melódicos. Combínala con la pentatónica menor en el blues para un sonido clásico."),
            new ScaleDef("Blues", new int[]{0, 3, 5, 6, 7, 10}, "Otras",
                    "• Carácter: cruda, expresiva y con mordida.\n• Acordes: 7 (blues mayor), m7 (blues menor), rock.\n• Notas objetivo: Tónica, 3ªm, 5ª y la 'blue note' (b5 como paso).\n• Contexto: blues, rock clásico, funk y jazz. Nunca te quedes parado mucho rato en la b5: resuélvela rápido hacia la 4ª o la 5ª.")
    };

    public static final ChordDef[] CHORDS = {
            new ChordDef("Mayor", new int[]{0, 4, 7},
                    "• Carácter: estable, abierto y luminoso (T, 3ªM, 5ªJ).\n• Escalas ideales para improvisar: Mayor (Jónica), Pentatónica mayor o Lidia (si es grado IV).\n• Notas clave del solo: la 3ªM define su personalidad mayor.\n• Contexto: pilar del pop, rock, folk y música clásica."),
            new ChordDef("Menor", new int[]{0, 3, 7},
                    "• Carácter: melancólico, serio o agresivo (T, 3ªm, 5ªJ).\n• Escalas ideales: Menor natural (Eólica), Pentatónica menor, Dórica (groove/funk) o Frigia (oscuro/metal).\n• Notas clave: la 3ªm y la 5ªJ.\n• Contexto: baladas, rock, metal y progresiones menores."),
            new ChordDef("Dominante 7", new int[]{0, 4, 7, 10},
                    "• Carácter: tensión con empuje bluesero que pide resolver (T, 3ªM, 5ªJ, 7ªm).\n• Escalas ideales: Mixolidia, Blues o Pentatónica menor (en blues); Menor armónica (si resuelve a menor); Alterada / ST en jazz.\n• Notas clave: el tritono entre 3ªM y 7ªm.\n• Contexto: blues de 12 compases, rock clásico, funk y grado V en jazz."),
            new ChordDef("Mayor 7", new int[]{0, 4, 7, 11},
                    "• Carácter: cálido, soñador y sofisticado (T, 3ªM, 5ªJ, 7ªM).\n• Escalas ideales: Mayor (Jónica), Lidia (sin notas a evitar) o Pentatónica mayor.\n• Notas clave: 3ªM y 7ªM (evita reposar en la 4ª justa).\n• Contexto: jazz, bossa nova, neo-soul y baladas modernas."),
            new ChordDef("Menor 7", new int[]{0, 3, 7, 10},
                    "• Carácter: menor suave, moderno y con groove (T, 3ªm, 5ªJ, 7ªm).\n• Escalas ideales: Dórica (la opción más versátil), Pentatónica menor, Blues o Menor natural.\n• Notas clave: 3ªm, 7ªm y 6ªM (si usas dórico).\n• Contexto: funk, R&B, jazz (grado ii) y pop."),
            new ChordDef("Menor 7b5 (semidisminuido)", new int[]{0, 3, 6, 10},
                    "• Carácter: tenso y suspensivo (T, 3ªm, b5, 7ªm).\n• Escalas ideales: Locria o Eólica b5 (más cantable en jazz).\n• Notas clave: 3ªm y b5.\n• Contexto: grado ii° en tonalidad menor (ii°–V–i), jazz y metal."),
            new ChordDef("Disminuido 7", new int[]{0, 3, 6, 9},
                    "• Carácter: dramático y simétrico (T, 3ªm, b5, bb7). Se repite cada 3 trastes.\n• Escalas ideales: Tono–semitono (disminuida simétrica) o arpegio directo.\n• Notas clave: todas sus notas funcionan como tensión de paso.\n• Contexto: metal neoclásico (sweep), música clásica y jazz."),
            new ChordDef("Aumentado", new int[]{0, 4, 8},
                    "• Carácter: misterioso, tenso y flotante (T, 3ªM, #5).\n• Escalas ideales: Lidia #5 o escala de tonos enteros.\n• Notas clave: la #5 que empuja hacia el siguiente acorde.\n• Contexto: acorde de paso hacia un acorde mayor o menor."),
            new ChordDef("Menor con 7ª mayor", new int[]{0, 3, 7, 11},
                    "• Carácter: cinematográfico, enigmático y profundo (T, 3ªm, 5ªJ, 7ªM).\n• Escalas ideales: Menor melódica o Menor armónica.\n• Notas clave: el contraste entre la 3ªm y la 7ªM.\n• Contexto: cine, jazz y finales menores.")
    };

    public static final StyleDef[] STYLES = {
            new StyleDef("Sweep 3 cuerdas (inicio)", 3, 5, false, 2, "Cuerdas 3, 2 y 1. Una nota por cuerda y un solo barrido de púa."),
            new StyleDef("Sweep 4 cuerdas", 2, 5, false, 2, "Cuerdas 4 a 1. Misma idea con un barrido más largo."),
            new StyleDef("Sweep 5 cuerdas clásico", 1, 5, false, 3, "Cuerdas 5 a 1, la base del estilo neoclásico. Sube con púa abajo y baja con púa arriba."),
            new StyleDef("Neoclásico 5 cuerdas + giro", 1, 5, true, 4, "Arriba haces hammer-on y pull-off antes de bajar. Recurso típico de Malmsteen y Becker."),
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

    // Allowed scales strictly follow harmonic compatibility for each progression!
    public static final ProgDef[] PROGRESSIONS = {
            new ProgDef("I – IV – V – I",
                    new ChordStep[]{cs(0, "M"), cs(5, "M"), cs(7, "M"), cs(0, "M")}, 0, "Tonalidad mayor",
                    new int[]{0, 18}, "Cadencia clásica de rock, pop y folk. Usa Mayor (Jónica) o Pentatónica mayor."),
            new ProgDef("I – V – vi – IV (pop)",
                    new ChordStep[]{cs(0, "M"), cs(7, "M"), cs(9, "m"), cs(5, "M")}, 0, "Tonalidad mayor",
                    new int[]{0, 18}, "La progresión más famosa del pop y rock moderno. Todo encaja con la escala Mayor o Pentatónica mayor."),
            new ProgDef("vi – IV – I – V",
                    new ChordStep[]{cs(9, "m"), cs(5, "M"), cs(0, "M"), cs(7, "M")}, 0, "Tonalidad mayor",
                    new int[]{0, 18}, "Variante emotiva y épica en tonalidad mayor. Prueba enfatizando la tónica del acorde actual."),
            new ProgDef("I – vi – IV – V (años 50)",
                    new ChordStep[]{cs(0, "M"), cs(9, "m"), cs(5, "M"), cs(7, "M")}, 0, "Tonalidad mayor",
                    new int[]{0, 18}, "Progresión doo-wop y balada clásica. Perfecta para practicar melodías cantables."),
            new ProgDef("I – IV – V – IV (rock)",
                    new ChordStep[]{cs(0, "M"), cs(5, "M"), cs(7, "M"), cs(5, "M")}, 0, "Tonalidad mayor",
                    new int[]{0, 18, 4}, "Rock directo de riffs y solos. Funciona muy bien con Mayor, Pentatónica mayor o Mixolidia."),
            new ProgDef("I – bVII – IV – I (rock mixolidio)",
                    new ChordStep[]{cs(0, "M"), cs(10, "M"), cs(5, "M"), cs(0, "M")}, 4, "Tonalidad mayor",
                    new int[]{4, 18, 17, 19}, "Cadencia típica de rock clásico (Sweet Home Alabama, AC/DC). Usa Mixolidia o Pentatónicas."),
            new ProgDef("Canon de Pachelbel",
                    new ChordStep[]{cs(0, "M"), cs(7, "M"), cs(9, "m"), cs(4, "m"), cs(5, "M"), cs(0, "M"), cs(5, "M"), cs(7, "M")}, 0, "Tonalidad mayor",
                    new int[]{0, 18}, "Progresión larga diatónica ideal para practicar enlaces suaves y modos sobre cada acorde."),
            new ProgDef("Círculo de quintas diatónico",
                    new ChordStep[]{cs(0, "M"), cs(5, "M"), cs(11, "o"), cs(4, "m"), cs(9, "m"), cs(2, "m"), cs(7, "M"), cs(0, "M")}, 0, "Tonalidad mayor",
                    new int[]{0}, "Recorre los 7 acordes diatónicos de la tonalidad mayor. Excelente para dominar los modos."),
            new ProgDef("ii – V – I (jazz)",
                    new ChordStep[]{cs(2, "m7"), cs(7, "7"), cs(0, "M7"), cs(0, "M7")}, 0, "Tonalidad mayor",
                    new int[]{0, 18}, "La cadencia fundamental del jazz. En modo por acorde: Dórica → Mixolidia → Jónica."),
            new ProgDef("I – vi – ii – V (jazz)",
                    new ChordStep[]{cs(0, "M7"), cs(9, "m7"), cs(2, "m7"), cs(7, "7")}, 0, "Tonalidad mayor",
                    new int[]{0, 18}, "Turnaround clásico de jazz y bossa nova. Enfatiza las notas del acorde en cada cambio."),
            new ProgDef("Blues de 12 compases",
                    new ChordStep[]{cs(0, "7"), cs(0, "7"), cs(0, "7"), cs(0, "7"), cs(5, "7"), cs(5, "7"), cs(0, "7"), cs(0, "7"), cs(7, "7"), cs(5, "7"), cs(0, "7"), cs(7, "7")}, 19, "Blues",
                    new int[]{19, 17, 4, 18}, "Estándar del blues. Usa escala de Blues, Pentatónica menor o Mixolidia sobre cada acorde dominante."),
            new ProgDef("Blues menor de 12 compases",
                    new ChordStep[]{cs(0, "m7"), cs(0, "m7"), cs(0, "m7"), cs(0, "m7"), cs(5, "m7"), cs(5, "m7"), cs(0, "m7"), cs(0, "m7"), cs(8, "7"), cs(7, "7"), cs(0, "m7"), cs(7, "7")}, 19, "Blues",
                    new int[]{19, 17, 5, 7}, "Blues oscuro y expresivo (Thrill Is Gone). Funciona con Blues, Pentatónica menor, Menor natural o Armónica."),
            new ProgDef("i – VII – VI – V (andaluza)",
                    new ChordStep[]{cs(0, "m"), cs(10, "M"), cs(8, "M"), cs(7, "M")}, 5, "Tonalidad menor",
                    new int[]{5, 17, 19, 7}, "Cadencia flamenca y rockera. Prueba Menor natural, Pentatónica menor o Menor armónica sobre el V."),
            new ProgDef("i – VI – III – VII",
                    new ChordStep[]{cs(0, "m"), cs(8, "M"), cs(3, "M"), cs(10, "M")}, 5, "Tonalidad menor",
                    new int[]{5, 17, 19}, "Progresión épica muy común en rock, metal melódico y pop moderno."),
            new ProgDef("i – iv – VII – III (menor rock)",
                    new ChordStep[]{cs(0, "m"), cs(5, "m"), cs(10, "M"), cs(3, "M")}, 5, "Tonalidad menor",
                    new int[]{5, 17, 19}, "Progresión sólida en tonalidad menor para solos melódicos y fraseo."),
            new ProgDef("i – iv – V – i (menor clásica)",
                    new ChordStep[]{cs(0, "m"), cs(5, "m"), cs(7, "7"), cs(0, "m")}, 7, "Tonalidad menor",
                    new int[]{7, 5, 17}, "Cadencia menor con dominante V7. La Menor armónica brilla especialmente sobre el acorde V7."),
            new ProgDef("ii° – V – i (jazz menor)",
                    new ChordStep[]{cs(2, "hd"), cs(7, "7"), cs(0, "m7"), cs(0, "m7")}, 7, "Tonalidad menor",
                    new int[]{7, 5, 17}, "Cadencia menor de jazz. Usa Menor armónica o Eólica sobre cada acorde (en modo por acorde resalta la tónica).")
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

    public static int findScaleIdxByIntervals(int[] iv) {
        for (int i = 0; i < SCALES.length; i++) {
            if (Arrays.equals(SCALES[i].intervals, iv)) return i;
        }
        return -1;
    }

    public static String romanDegree(int idx) {
        return idx >= 0 && idx < ROMAN.length ? ROMAN[idx] : String.valueOf(idx + 1);
    }

    /**
     * Computes the harmonic avoid note (semitones from chord root) for a given mode and chord quality.
     * Returns -1 if there is no classic avoid note (e.g. Lydian, Pentatonic, Blues).
     */
    public static int getAvoidSemitone(int[] modeIv, String quality) {
        if (modeIv.length < 7) return -1; // Pentatonic & blues have no avoid notes
        // Lydian (has #4 = 6, no natural 4th = 5) -> no avoid notes!
        if (contains(modeIv, 4) && contains(modeIv, 6) && !contains(modeIv, 5)) return -1;
        // Ionian / Mixolydian (major 3rd + natural 4th) -> avoid 4th (+5)
        if (contains(modeIv, 4) && contains(modeIv, 5)) return 5;
        // Phrygian / Locrian (minor 3rd + b2) -> avoid b2 (+1)
        if (contains(modeIv, 3) && contains(modeIv, 1)) return 1;
        // Aeolian / Harmonic minor (minor 3rd + b6 = 8, no b2) -> avoid b6 (+8) over static m/m7
        if (contains(modeIv, 3) && contains(modeIv, 8) && ("m".equals(quality) || "m7".equals(quality))) return 8;
        return -1;
    }

    public static String getAvoidReason(int avoidSemi, int chordRoot, boolean spanish) {
        return getAvoidReason(avoidSemi, chordRoot, spanish, null);
    }

    public static String getAvoidReason(int avoidSemi, int chordRoot, boolean spanish, int[] modeIv) {
        if (avoidSemi < 0) return null;
        String n = noteName(chordRoot + avoidSemi, spanish);
        // Phrygian (has b2 and b6): flag both b2 and b6 (e.g. F and C over Em7 in C major)
        if (avoidSemi == 1 && modeIv != null && contains(modeIv, 3) && contains(modeIv, 8) && contains(modeIv, 7)) {
            String n6 = noteName(chordRoot + 8, spanish);
            return "Evitar reposar en " + n + " (b2) y " + n6 + " (b6 sobre la 5ª)";
        }
        switch (avoidSemi) {
            case 5: return "Evitar reposar en " + n + " (4ª justa: choca con la 3ª mayor)";
            case 1: return "Evitar reposar en " + n + " (b2: tensión muy áspera)";
            case 8: return "Evitar reposar en " + n + " (b6: choca con la 5ª justa)";
            default: return "Evitar reposar en " + n;
        }
    }

    public static String formatScaleFormula(int[] iv, int root, boolean spanish) {
        String[] deg = {"1", "b2", "2", "b3", "3", "4", "b5", "5", "b6", "6", "b7", "7"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < iv.length; i++) {
            if (i > 0) sb.append(" ");
            sb.append(deg[mod12(iv[i])]);
        }
        sb.append(" · ");
        for (int i = 0; i < iv.length; i++) {
            if (i > 0) sb.append(" ");
            sb.append(noteName(root + iv[i], spanish));
        }
        return sb.toString();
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

    private static final Map<String, List<Pattern>> PATS_CACHE = new HashMap<>();
    private static final Map<String, List<Pattern>> OCT_CACHE = new HashMap<>();

    public static List<Pattern> allPats(int[] iv, int root) {
        String key = Arrays.toString(iv) + ":" + mod12(root);
        List<Pattern> cached = PATS_CACHE.get(key);
        if (cached != null) return cached;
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
        PATS_CACHE.put(key, out);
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
        int total = n + 1;
        int[] midis = new int[total];
        for (int i = 0; i < n; i++) {
            midis[i] = m0 + iv[i];
        }
        midis[n] = m0 + 12;

        int[] counts;
        if (n <= 5) counts = new int[]{2, 2, total - 4};
        else if (n == 6) counts = new int[]{2, 3, total - 5};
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
        String key = Arrays.toString(iv) + ":" + mod12(root);
        List<Pattern> cached = OCT_CACHE.get(key);
        if (cached != null) return cached;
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
        OCT_CACHE.put(key, out);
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
        return new Bundle(p.notes, upAndDown(p.notes), p, p.notes.size(), iv, root, detectModeName(iv), -1, null);
    }

    /**
     * Builds all diatonic modes going UP (I → II → ... → N) and BACK DOWN (N-1 → ... → I),
     * for the "Modos ida y vuelta (N veces cada uno)" exercise.
     */
    public static List<Bundle> buildDiatonicModesCycle(int parentScaleIdx, int keyRoot, boolean octave3Str) {
        int[] iv0 = SCALES[parentScaleIdx].intervals;
        List<Bundle> up = new ArrayList<>();
        for (int d = 0; d < iv0.length; d++) {
            int modeRoot = (keyRoot + iv0[d]) % 12;
            int[] modeIv = new int[iv0.length];
            for (int j = 0; j < iv0.length; j++) {
                modeIv[j] = mod12(iv0[(d + j) % iv0.length] - iv0[d]);
            }
            int[] sel = octave3Str ? defOctaveSel(modeIv, modeRoot) : defSel(modeIv, modeRoot);
            Pattern p = octave3Str ? mkOctavePat(modeIv, sel[0], sel[1], modeRoot) : mkPat(modeIv, sel[0], sel[1], modeRoot);
            String label = "↑ " + romanDegree(d) + " · " + detectModeName(modeIv);
            up.add(new Bundle(p.notes, upAndDown(p.notes), p, p.notes.size(), modeIv, modeRoot, label, -1, null));
        }
        List<Bundle> cycle = new ArrayList<>(up);
        // Add return journey (Vuelta: VII-1 down to II)
        for (int d = up.size() - 2; d >= 1; d--) {
            Bundle src = up.get(d);
            String downLabel = src.modeLabel.replace("↑ ", "↓ ");
            cycle.add(new Bundle(src.list, src.seq, src.pattern, src.upLen, src.iv, src.root, downLabel, -1, null));
        }
        return cycle;
    }

    public static Bundle patB(int[] iv, int root, int area, boolean octave3Str,
                              int avoidSemi, String avoidReason) {
        List<Pattern> all = octave3Str ? allOctavePats(iv, root) : allPats(iv, root);
        if (all.isEmpty()) {
            return new Bundle(Collections.emptyList(), Collections.emptyList(), null, 0,
                    iv, root, detectModeName(iv), avoidSemi, avoidReason);
        }
        all.sort((a, b) -> {
            double da = Math.abs((a.minF + a.maxF) / 2.0 - area);
            double db = Math.abs((b.minF + b.maxF) / 2.0 - area);
            return Double.compare(da, db);
        });
        Pattern p = all.get(0);
        return new Bundle(p.notes, upAndDown(p.notes), p, p.notes.size(),
                iv, root, detectModeName(iv), avoidSemi, avoidReason);
    }

    public static Bundle patTonicPos(int[] iv, int root, int area, boolean octave3Str,
                                     int avoidSemi, String avoidReason) {
        if (octave3Str) {
            return patB(iv, root, area, true, avoidSemi, avoidReason);
        }
        List<Pattern> all = allPats(iv, root);
        List<Pattern> tonicPats = new ArrayList<>();
        for (Pattern p : all) {
            if (p.s == 0) tonicPats.add(p);
        }
        if (tonicPats.isEmpty()) tonicPats = all;
        if (tonicPats.isEmpty()) {
            return new Bundle(Collections.emptyList(), Collections.emptyList(), null, 0,
                    iv, root, detectModeName(iv), avoidSemi, avoidReason);
        }
        tonicPats.sort((a, b) -> {
            double da = Math.abs((a.minF + a.maxF) / 2.0 - area) + (a.minF == 0 ? 1.5 : 0);
            double db = Math.abs((b.minF + b.maxF) / 2.0 - area) + (b.minF == 0 ? 1.5 : 0);
            return Double.compare(da, db);
        });
        Pattern p = tonicPats.get(0);
        return new Bundle(p.notes, upAndDown(p.notes), p, p.notes.size(),
                iv, root, detectModeName(iv), avoidSemi, avoidReason);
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
            return new Bundle(Collections.emptyList(), Collections.emptyList(), null, 0, iv, root, null, -1, null);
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
        return new Bundle(list, seq, null, upLen, iv, root, null, -1, null);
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
        return new Bundle(list, upAndDown(list), null, list.size(), iv, root, null, -1, null);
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

        Bundle fixedBase = patB(iv0, root, area, octave3Str, -1, null);

        for (ChordStep cs : pr.chords) {
            int cr = (root + cs.offset) % 12;
            int[] civ = QUALITY_IV.get(cs.quality);
            if (civ == null) civ = new int[]{0, 4, 7};
            pb.roots.add(cr);
            pb.qualities.add(cs.quality);
            pb.names.add(noteName(cr, spanish) + QUALITY_SUFFIX.getOrDefault(cs.quality, ""));
            pb.voicings.add(voice(cr, civ));

            int[] chordModeIv = modalIntervals(iv0, root, cr, cs.quality);
            int avoidSemi = getAvoidSemitone(chordModeIv, cs.quality);
            String avoidReason = getAvoidReason(avoidSemi, cr, spanish, chordModeIv);

            Bundle b;
            if ("arp".equals(pracType)) {
                StyleDef sty = STYLES[styleIdx];
                b = sty.lowStr >= 0 ? buildSweep(civ, sty, cr, pos) : winSeq(civ, cr, pos);
            } else if ("modo_fijo".equals(pracType)) {
                String mName = detectModeName(chordModeIv);
                boolean diatonic = indexOf(iv0, mod12(cr - root)) >= 0;
                if (diatonic && fixedBase.pattern != null && !fixedBase.list.isEmpty()) {
                    b = new Bundle(fixedBase.list, fixedBase.seq, fixedBase.pattern,
                            fixedBase.upLen, chordModeIv, cr, mName, avoidSemi, avoidReason);
                } else {
                    b = patB(chordModeIv, cr, area, octave3Str, avoidSemi, avoidReason);
                }
            } else if ("modo_pos".equals(pracType)) {
                b = patTonicPos(chordModeIv, cr, area, octave3Str, avoidSemi, avoidReason);
            } else {
                // "tono" - compute avoid note relative to the active chord!
                int avoidRelToKey = -1;
                if (avoidSemi >= 0) {
                    int avoidPitch = mod12(cr + avoidSemi);
                    if (contains(iv0, mod12(avoidPitch - root))) {
                        avoidRelToKey = mod12(avoidPitch - root);
                    }
                }
                b = patB(iv0, root, area, octave3Str, avoidRelToKey, avoidReason);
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
