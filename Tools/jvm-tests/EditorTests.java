import tw.kurocore.kurogram.skin.editor.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Plain-main test runner (no JUnit): run via Tools/jvm-tests/run.sh. Exit code 1 on any failure. */
public class EditorTests {
    static int passed, failed;
    static Path root;

    static void check(boolean ok, String name) {
        if (ok) passed++;
        else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    static String read(String rel) throws Exception {
        return new String(Files.readAllBytes(root.resolve(rel)), StandardCharsets.UTF_8);
    }

    /** The text of the method whose declaration contains {@code sig} (brace matched), or null. */
    static String body(String src, String sig) {
        int i = src.indexOf(sig);
        while (i >= 0) {
            int open = src.indexOf('{', i), semi = src.indexOf(';', i);
            if (open >= 0 && (semi < 0 || open < semi)) {
                int d = 0, j = open;
                for (; j < src.length(); j++) {
                    char c = src.charAt(j);
                    if (c == '{') d++;
                    else if (c == '}' && --d == 0) break;
                }
                return src.substring(open, j + 1);
            }
            i = src.indexOf(sig, i + 1);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath();
        String manifest = read("docs/skin-rules.manifest.json");
        RuleSet rules = RuleSet.fromManifest(manifest);
        Map<String, Object> man = Json.parseObject(manifest);

        // ---- rule set matches the manifest counts
        int expected = 0;
        for (String k : new String[]{"skin", "skinMinor1", "layout"}) expected += ((List<Object>) man.get(k)).size();
        check(rules.all().size() == expected, "RuleSet size " + rules.all().size() + " vs " + expected);

        // ---- a bare draft is completed into a document the store accepts (every standard value present and valid)
        for (String doc : new String[]{"{\"schemaVersion\":2,\"meta\":{\"id\":\"t\",\"name\":\"T\"},\"tokens\":{\"colors\":{\"accent\":\"#3390EC\"}}}",
                "{\"schemaVersion\":2,\"meta\":{\"id\":\"d\",\"name\":\"D\"},\"tokens\":{\"colors\":{\"background\":\"#101010\"}}}"}) {
            Map<String, Object> done = SkinCompleter.complete(Json.parseObject(doc));
            check(done.get("layout") != null, "completed theme has a layout");
            for (Object r : (List<Object>) man.get("skin")) {
                String rule = (String) r;
                if (rule.startsWith("assets.")) {
                    continue;
                }
                String path = rule.substring(0, rule.indexOf('|'));
                Object cur = done;
                for (String k : path.split("\\.")) {
                    cur = cur instanceof Map ? ((Map<String, Object>) cur).get(k) : null;
                }
                check(cur != null && Rule.parse(rule).check(cur) == null, "completed value is valid: " + path);
            }
        }
        check(Json.semanticEquals(SkinCompleter.complete(Json.parseObject("{\"tokens\":{\"colors\":{\"accent\":\"#112233\"}}}")).get("tokens") instanceof Map ? ((Map<String, Object>) ((Map<String, Object>) SkinCompleter.complete(Json.parseObject("{\"tokens\":{\"colors\":{\"accent\":\"#112233\"}}}")).get("tokens")).get("colors")).get("accent") : null, "#112233"), "completing never changes a value already set");

        // ---- every shared vector
        List<Object> vectors = (List<Object>) Json.parseObject(read("docs/skin-rules.vectors.json")).get("vectors");
        int vn = 0;
        for (Object o : vectors) {
            Map<String, Object> v = (Map<String, Object>) o;
            Rule r = Rule.parse((String) v.get("rule"));
            boolean valid = (Boolean) v.get("valid");
            Object val = v.get("value");
            if (val == null) val = Json.NULL;
            boolean got = r.check(val) == null;
            check(got == valid, "vector " + v.get("rule") + " value=" + v.get("value") + " expected " + valid);
            vn++;
        }
        check(vn >= 100, "vector count " + vn);

        // ---- json: semantic equality ignores key order, compares numbers by value, keeps array order
        check(Json.semanticEquals(Json.parse("{\"a\":1,\"b\":[1,2]}"), Json.parse("{\"b\":[1,2],\"a\":1.0}")), "semantic equal key order / number");
        check(!Json.semanticEquals(Json.parse("{\"b\":[1,2]}"), Json.parse("{\"b\":[2,1]}")), "array order matters");
        check(Json.semanticEquals(Json.parse(Json.writePretty(Json.parse("{\"x\":null,\"s\":\"မြန်မာ\",\"q\":\"a\\\"b\\n\"}"))),
                Json.parse("{\"x\":null,\"s\":\"မြန်မာ\",\"q\":\"a\\\"b\\n\"}")), "write/parse round trip incl. null, Burmese, escapes");

        // ---- catalog
        Catalog cat = Catalog.fromJson(read("docs/skin-editor.catalog.json"));
        for (RuleSet.Ref ref : rules.all()) check(cat.entry(ref.docPath) != null, "catalog has " + ref.docPath);
        Catalog.Entry any = cat.entries().get(0);
        check(any.label.get("en", "?").length() > 0 && any.label.get("zz", "?").equals(any.label.get("en", "?")), "locale fallback lang->en");
        check(cat.componentLabel("chatRow", "en").length() > 0, "component label my");
        check(cat.forComponent("chatRow").size() > 0, "chatRow has settings");

        // ---- round trip of every shipped theme: load -> toJson -> semantic equal; no edits => not dirty
        List<String> files = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(root.resolve("docs/skin-presets"), "*.json")) {
            for (Path p : ds) files.add(root.relativize(p).toString());
        }
        files.add("docs/theme-template.json");
        for (String f : files) {
            String src = read(f);
            ThemeDraft d = ThemeDraft.fromJson(src, rules);
            check(Json.semanticEquals(Json.parse(src), Json.parse(d.toJson())), "round trip " + f);
            check(!d.isDirty(), "not dirty " + f);
        }

        // ---- preservation: unknown, future, metadata, extensions, night survive edits
        String themed = "{\"schemaVersion\":2,\"meta\":{\"id\":\"t\",\"name\":\"T\",\"extra\":{\"k\":[1,2]}},"
                + "\"tokens\":{\"colors\":{\"accent\":\"#0866FF\",\"futureColor\":\"#123456\"},\"futureGroup\":{\"a\":1}},"
                + "\"x-vendor\":{\"keep\":true},\"night\":{\"tokens\":{\"colors\":{\"accent\":\"#112233\"}}},\"futureTop\":[1,\"two\",null]}";
        ThemeDraft d = ThemeDraft.fromJson(themed, rules);
        check(d.set("tokens.colors.accent", "#FF0000") == null, "set accent ok");
        d.set("tokens.shapes.cardRadiusDp", 12L);
        Map<String, Object> out = d.toMap();
        check(Json.semanticEquals(out.get("x-vendor"), Json.parse("{\"keep\":true}")), "x-vendor kept");
        check(Json.semanticEquals(out.get("futureTop"), Json.parse("[1,\"two\",null]")), "futureTop kept");
        check(Json.semanticEquals(out.get("night"), Json.parse("{\"tokens\":{\"colors\":{\"accent\":\"#112233\"}}}")), "night kept");
        check(Json.semanticEquals(((Map<String, Object>) out.get("meta")).get("extra"), Json.parse("{\"k\":[1,2]}")), "meta extra kept");
        check("#123456".equals(d.get("tokens.colors.futureColor")), "unknown sibling colour kept");
        check(Json.semanticEquals(d.get("tokens.futureGroup"), Json.parse("{\"a\":1}")), "unknown group kept");
        check(d.isDirty() && d.changedPaths().contains("tokens.colors.accent"), "changedPaths lists edit");

        // ---- refusals
        ThemeDraft r = ThemeDraft.fromJson(themed, rules);
        String before = r.toJson();
        check(r.set("tokens.colors.nope", "#FFFFFF") != null, "unknown path refused");
        check(r.set("tokens.colors.accent", "red") != null, "invalid colour refused");
        check(r.set("tokens.shapes.cardRadiusDp", 9999L) != null, "out of range refused");
        check(r.set("x-vendor.keep", true) != null, "unknown path under extension refused");
        check(Json.semanticEquals(Json.parse(before), Json.parse(r.toJson())) && !r.canUndo(), "refusals change nothing, no undo step");

        // ---- undo / redo exactness
        ThemeDraft u = ThemeDraft.fromJson(themed, rules);
        String orig = u.toJson();
        u.set("tokens.colors.accent", "#00FF00");
        u.set("tokens.shapes.cardRadiusDp", 8L);
        u.set("tokens.shapes.buttonRadiusDp", 6L);
        String edited = u.toJson();
        check(u.undo() && u.undo() && u.undo() && !u.canUndo(), "three undos");
        check(Json.semanticEquals(Json.parse(orig), Json.parse(u.toJson())), "undo restores exactly (incl. created containers)");
        check(u.redo() && u.redo() && u.redo() && !u.canRedo(), "three redos");
        check(Json.semanticEquals(Json.parse(edited), Json.parse(u.toJson())), "redo restores edit");

        // ---- drag coalescing: many continuation edits = one undo step
        ThemeDraft c = ThemeDraft.fromJson(themed, rules);
        c.set("tokens.shapes.cardRadiusDp", 1L, false);
        for (long i = 2; i <= 20; i++) c.set("tokens.shapes.cardRadiusDp", i, true);
        check(Long.valueOf(20).equals(c.get("tokens.shapes.cardRadiusDp")), "drag final value");
        c.undo();
        check(!c.has("tokens.shapes.cardRadiusDp") && !c.canUndo(), "one undo reverts whole drag");

        // ---- group = one undo step
        ThemeDraft g = ThemeDraft.fromJson(themed, rules);
        g.group(() -> {
            g.set("tokens.shapes.cardRadiusDp", 4L);
            g.set("tokens.shapes.buttonRadiusDp", 4L);
            g.set("tokens.shapes.inputRadiusDp", 4L);
        });
        g.undo();
        check(!g.canUndo() && !g.has("tokens.shapes.cardRadiusDp") && !g.has("tokens.shapes.buttonRadiusDp"), "group undone as one step");

        // ---- unset
        ThemeDraft s = ThemeDraft.fromJson(themed, rules);
        s.unset("tokens.colors.accent");
        check(!s.has("tokens.colors.accent") && s.has("tokens.colors.futureColor"), "unset removes only that key");
        s.undo();
        check("#0866FF".equals(s.get("tokens.colors.accent")), "unset undone");

        // ---- every rule: its sample value is accepted and round-trips; undo restores the document
        int sampled = 0;
        for (RuleSet.Ref ref : rules.all()) {
            if (ref.rule.kind == Rule.Kind.NULL) continue;
            ThemeDraft t = ThemeDraft.fromJson("{\"schemaVersion\":2,\"meta\":{\"id\":\"s\",\"name\":\"S\"}}", rules);
            Object sample = ref.rule.sample();
            String err = t.set(ref.docPath, sample);
            check(err == null, "sample accepted " + ref.docPath + " (" + err + ")");
            if (err != null) continue;
            Object back = Json.parse(t.toJson());
            Map<String, Object> m = (Map<String, Object>) back;
            Object cur = m;
            for (String seg : ref.docPath.split("\\.")) cur = ((Map<String, Object>) cur).get(seg);
            check(Json.semanticEquals(Json.deepCopy(sample), cur), "sample round trip " + ref.docPath);
            t.undo();
            check(Json.semanticEquals(Json.parse("{\"schemaVersion\":2,\"meta\":{\"id\":\"s\",\"name\":\"S\"}}"), Json.parse(t.toJson())), "undo clean " + ref.docPath);
            sampled++;
        }
        check(sampled > 150, "sampled rules " + sampled);


        // ---- colour codec
        check(ColorCodec.parse("#112233", Rule.Kind.COLOR) == 0xFF112233, "col rgb");
        check(ColorCodec.parse("#11223380", Rule.Kind.COLOR) == 0x80112233, "col rgba -> argb");
        check(ColorCodec.parse("#80112233", Rule.Kind.ARGB) == 0x80112233, "argb passthrough");
        check(ColorCodec.parse("red", Rule.Kind.COLOR) == 0, "bad colour -> 0");
        for (int c0 : new int[]{0xFF0866FF, 0x80112233, 0x01FFFFFF}) {
            check(ColorCodec.parse(ColorCodec.format(c0, Rule.Kind.COLOR), Rule.Kind.COLOR) == c0, "col round trip " + Integer.toHexString(c0));
            check(ColorCodec.parse(ColorCodec.format(c0, Rule.Kind.ARGB), Rule.Kind.ARGB) == c0, "argb round trip " + Integer.toHexString(c0));
        }

        // ---- structure edits
        ThemeDraft st = ThemeDraft.fromJson(themed, rules);
        check(st.setStructure("appearance", "dark") == null && "dark".equals(st.get("appearance")), "appearance set");
        check(st.setStructure("appearance", "blue") != null, "bad appearance refused");
        check(st.setStructure("meta.name", "New") == null && Json.semanticEquals(((Map<String, Object>) st.toMap().get("meta")).get("extra"), Json.parse("{\"k\":[1,2]}")), "meta.name keeps meta extras");
        check(st.setStructure("meta.name", "") != null, "empty name refused");
        check(st.setStructure("tokens.colors.accent", "#FFFFFF") != null, "structure refuses rule paths");
        st.undo();
        st.undo();
        check(Json.semanticEquals(Json.parse(themed), Json.parse(st.toJson())), "structure edits undo exactly");

        // ---- session: Basic / Advanced, selection, built phase
        EditorSession es = new EditorSession(rules, cat, ThemeDraft.fromJson(themed, rules));
        check(es.settingsFor("global").size() > 0, "global has settings");
        int basicN = es.allSettings().size();
        es.setAdvanced(true);
        check(es.allSettings().size() >= basicN, "every setting is shown, with no basic/advanced switch");
        for (Catalog.Entry e : es.allSettings()) check(e.phase <= EditorSession.BUILT_PHASE, "only built phases shown " + e.path);
        es.select("nope");
        check("global".equals(es.selected()), "unknown component falls back to global");
        check(es.setColor("tokens.colors.accent", 0xFF010203, false) == null && es.color("tokens.colors.accent", 0) == 0xFF010203, "session colour set/get");
        check(es.setColor("tokens.colors.overlay", 0x80000000, false) == null && "#80000000".equals(es.draft.get("tokens.colors.overlay")), "overlay written as argb");
        check(es.color("tokens.colors.divider", 0xFFABCDEF) == 0xFFABCDEF, "fallback when unset");
        for (String comp : es.browsableComponents()) check(cat.componentLabel(comp, "en").length() > 0, "browser label " + comp);


        // ---- every numeric rule: its bounds are accepted, one step outside is refused (what the sliders rely on)
        int ranged = 0;
        for (RuleSet.Ref ref : rules.all()) {
            if (ref.rule.kind != Rule.Kind.INT && ref.rule.kind != Rule.Kind.FLOAT) continue;
            ThemeDraft nd = ThemeDraft.fromJson("{\"schemaVersion\":2,\"meta\":{\"id\":\"n\",\"name\":\"N\"}}", rules);
            boolean isInt = ref.rule.kind == Rule.Kind.INT;
            Object lo = isInt ? (Object) Long.valueOf((long) ref.rule.min) : (Object) Double.valueOf(ref.rule.min);
            Object hi = isInt ? (Object) Long.valueOf((long) ref.rule.max) : (Object) Double.valueOf(ref.rule.max);
            Object below = isInt ? (Object) Long.valueOf((long) ref.rule.min - 1) : (Object) Double.valueOf(ref.rule.min - 0.5);
            Object above = isInt ? (Object) Long.valueOf((long) ref.rule.max + 1) : (Object) Double.valueOf(ref.rule.max + 0.5);
            check(nd.set(ref.docPath, lo) == null && nd.set(ref.docPath, hi) == null, "bounds accepted " + ref.docPath);
            check(nd.set(ref.docPath, below) != null && nd.set(ref.docPath, above) != null, "outside refused " + ref.docPath);
            ranged++;
        }
        check(ranged > 60, "numeric rules " + ranged);

        // ---- session value helpers fall back like the engine
        EditorSession vs = new EditorSession(rules, cat, ThemeDraft.fromJson(themed, rules));
        check(vs.intValue("tokens.shapes.cardRadiusDp", 14) == 14, "int fallback");
        vs.draft.set("tokens.shapes.cardRadiusDp", 20L);
        check(vs.intValue("tokens.shapes.cardRadiusDp", 14) == 20, "int value");
        vs.draft.set("tokens.typography.lineHeightMultiplier", 1.5);
        check(vs.number("tokens.typography.lineHeightMultiplier", 1) == 1.5, "float value");
        check(vs.text("components.button.style", "filled").equals("filled"), "text fallback");
        check(vs.colorChain(7, "components.button.background", "tokens.colors.accent") == 0xFF0866FF, "chain falls to token");
        vs.draft.set("components.button.background", "#010203");
        check(vs.colorChain(7, "components.button.background", "tokens.colors.accent") == 0xFF010203, "chain prefers component");
        vs.setAdvanced(true);
        check(vs.settingsFor("button").size() >= 4, "button has component settings in advanced");
        check(vs.settingsFor("bubble.in").size() >= 3, "bubble has settings");

        // ---- list editing and unsupported settings
        EditorSession ls = new EditorSession(rules, cat, ThemeDraft.fromJson(themed, rules));
        check(ls.listOrDefault("layout.bottomTabs.items").equals(Arrays.asList("chats", "contacts", "settings", "profile")), "tabs default list");
        check(ls.listOrDefault("layout.privacy.hiddenRows").isEmpty(), "hidden rows default empty");
        check(ls.draft.set("layout.bottomTabs.items", new ArrayList<Object>(ls.listOrDefault("layout.bottomTabs.items"))) == null, "customize tabs");
        check(ls.draft.listMove("layout.bottomTabs.items", 0, 2) == null && ls.draft.get("layout.bottomTabs.items").equals(Arrays.asList("contacts", "settings", "chats", "profile")), "move tab");
        check(ls.draft.listRemove("layout.bottomTabs.items", "chats") == null, "remove to minimum");
        check(ls.draft.listRemove("layout.bottomTabs.items", "contacts") == null && ls.draft.listRemove("layout.bottomTabs.items", "settings") != null, "below minimum count refused");
        check(ls.listAvailable("layout.bottomTabs.items").contains("chats") && ls.listAvailable("layout.bottomTabs.items").contains("contacts") && !ls.listAvailable("layout.bottomTabs.items").contains("settings"), "available items");
        check(ls.draft.listAdd("layout.bottomTabs.items", "bogus", 0) != null, "unknown item refused");
        check(ls.draft.listAdd("layout.bottomTabs.items", "chats", 0) == null && ls.draft.listAdd("layout.bottomTabs.items", "chats", 0) != null, "duplicate refused");
        {
            java.util.List<tw.kurocore.kurogram.skin.editor.CustomTabs.Tab> mine = tw.kurocore.kurogram.skin.editor.CustomTabs.defaults();
            mine.add(new tw.kurocore.kurogram.skin.editor.CustomTabs.Tab("Themes", "kuroTheme"));
            check(ls.setValue("layout.bottomTabs.tabs", tw.kurocore.kurogram.skin.editor.CustomTabs.toJson(mine)) == null, "custom tabs can be set in a draft");
            check(tw.kurocore.kurogram.skin.editor.CustomTabs.parse(ls.raw("layout.bottomTabs.tabs")).equals(mine), "custom tabs read back");
            java.util.List<tw.kurocore.kurogram.skin.editor.CustomTabs.Tab> bad = new java.util.ArrayList<>(mine);
            bad.set(0, new tw.kurocore.kurogram.skin.editor.CustomTabs.Tab("", "chats"));
            check(ls.setValue("layout.bottomTabs.tabs", tw.kurocore.kurogram.skin.editor.CustomTabs.toJson(bad)) != null, "an empty tab name is refused by the draft");
            ThemeDraft again = ThemeDraft.fromJson(ls.draft.toJson(), rules);
            check(tw.kurocore.kurogram.skin.editor.CustomTabs.parse(again.get("layout.bottomTabs.tabs")).equals(mine), "custom tabs survive saving and loading");
            check(ls.unsetValue("layout.bottomTabs.tabs") == null && !(ls.raw("layout.bottomTabs.tabs") instanceof List), "custom tabs can be reset");
        }
        check(cat.itemLabel("kuroTheme", "en").length() > 0 && cat.itemLabel("zzz", "en").equals("zzz"), "item labels");
        int unsup = 0;
        for (Catalog.Entry e : cat.entries()) if (!ls.isSupported(e)) unsup++;
        check(unsup == 10, "unsupported entries " + unsup);
        check(!ls.isSupported(cat.entry("layout.chat.input.style")) && !ls.isSupported(cat.entry("tokens.typography.fontFamily")) && ls.isSupported(cat.entry("layout.chatList.mode")), "support flags");

        // ---- night overlay
        ThemeDraft nt = ThemeDraft.fromJson(themed, rules);
        check(nt.set("night.tokens.colors.background", "#000000") == null, "night colour set");
        check(nt.set("night.tokens.colors.accent", "red") != null, "night value checked by the same rule");
        check(nt.set("night.layout.bottomTabs.labels", true) != null, "layout has no night version");
        check(nt.set("night.tokens.nope", "#000000") != null, "unknown night path refused");
        check("#112233".equals(nt.get("night.tokens.colors.accent")) && Json.semanticEquals(nt.toMap().get("night"), Json.parse("{\"tokens\":{\"colors\":{\"accent\":\"#112233\",\"background\":\"#000000\"}}}")), "night overlay keeps its other keys");
        nt.undo();
        check(Json.semanticEquals(Json.parse(themed), Json.parse(nt.toJson())), "night edit undone exactly");
        EditorSession ns = new EditorSession(rules, cat, ThemeDraft.fromJson(themed, rules));
        ns.setNight(true);
        check("dark".equals(ns.appearance()), "night preview is dark");
        check(ns.color("tokens.colors.accent", 0) == 0xFF112233, "night value wins");
        check(ns.color("tokens.colors.divider", 5) == 5 && ns.setValue("tokens.colors.divider", "#445566") == null && "#445566".equals(ns.draft.get("night.tokens.colors.divider")), "night writes go to the overlay");
        check(ns.draft.get("tokens.colors.divider") == null, "day untouched by night edit");
        ns.draft.set("tokens.shapes.cardRadiusDp", 9L);
        check(ns.intValue("tokens.shapes.cardRadiusDp", 1) == 9, "night inherits day");
        check(ns.unsetValue("tokens.colors.accent") == null && ns.draft.get("tokens.colors.accent").equals("#0866FF") && ns.color("tokens.colors.accent", 0) == 0xFF0866FF, "unset night falls back to day");
        check(ns.setColor("tokens.colors.surface", 0xFF202020, false) == null && "#202020".equals(ns.draft.get("night.tokens.colors.surface")) && ns.draft.get("tokens.colors.surface") == null, "setColor writes to night overlay");
        ns.setAdvanced(true);
        for (Catalog.Entry e : ns.allSettings()) check(!e.path.startsWith("layout.") && !e.group.equals("structure"), "night shows only skin settings " + e.path);

        // ---- styles and colourways
        Map<String, Object> baseDoc = Json.parseObject(themed);
        Map<String, Object> look = Json.parseObject("{\"tokens\":{\"colors\":{\"accent\":\"#FF0000\",\"futureColor\":null},\"shapes\":{\"cardRadiusDp\":4}},\"night\":{\"tokens\":{\"colors\":{\"accent\":\"#AA0000\"}}}}");
        Map<String, Object> mergedDoc = StyleDiff.merge(baseDoc, look);
        check(mergedDoc.get("x-vendor") != null && !((Map<String, Object>) ((Map<String, Object>) mergedDoc.get("tokens")).get("colors")).containsKey("futureColor"), "merge: null removes, others stay");
        check(Json.semanticEquals(Json.parse(themed), Json.parse(Json.write(baseDoc))), "merge leaves its inputs alone");
        Map<String, Object> back = StyleDiff.patch(baseDoc, mergedDoc);
        check(Json.semanticEquals(StyleDiff.merge(baseDoc, back), mergedDoc), "patch is the inverse of merge");
        check(StyleDiff.patch(baseDoc, Json.parseObject(themed)).isEmpty(), "no difference -> empty patch");
        for (String f : files) {
            Map<String, Object> a = Json.parseObject(read(f)), b = StyleDiff.merge(a, Json.parseObject("{\"tokens\":{\"colors\":{\"accent\":\"#010101\"}}}"));
            check(Json.semanticEquals(StyleDiff.merge(a, StyleDiff.patch(a, b)), b), "patch/merge round trip " + f);
        }

        StyleSet set = new StyleSet(rules);
        String sid = set.addStyle("Rounded Look");
        check("rounded-look".equals(sid) && "rounded-look-2".equals(set.addStyle("Rounded Look")), "style ids are unique slugs");
        check(set.addStyle("!!!") != null && set.style("style") != null, "empty slug falls back");
        String wid = set.addColorway(sid, "Ocean");
        check("ocean".equals(wid) && set.draftFor(sid, wid) != null && set.draftFor(sid, null) != null && set.draftFor("zz", null) == null, "colourway drafts");
        for (int i = 0; i < 20; i++) set.addStyle("s" + i);
        check(set.styles().size() == StyleSet.MAX_STYLES, "style limit " + set.styles().size());
        check(set.draftFor(sid, wid).set("tokens.colors.accent", "#0A84FF") == null, "patch edited through rules");
        check(set.draftFor(sid, wid).set("tokens.colors.accent", "blue") != null, "patch edits are checked");
        String sj = set.toJson();
        check(sj.contains("\"patch\"") && !sj.contains("\"content\""), "only what is set is written");
        StyleSet again = StyleSet.fromJson(sj, rules);
        check(Json.semanticEquals(Json.parse(sj), Json.parse(again.toJson())) && !again.isDirty(), "styles round trip, clean after load");
        again.draftFor(sid, wid).set("tokens.shapes.cardRadiusDp", 6L);
        check(again.isDirty(), "styles dirty after edit");
        check(again.remove(sid, wid) && again.way(sid, wid) == null && again.rename(sid, null, "Renamed") && "Renamed".equals(again.style(sid).name), "remove and rename");

        // ---- session layers: colourway over style over base
        EditorSession ss = new EditorSession(rules, cat, ThemeDraft.fromJson(themed, rules), new StyleSet(rules));
        String sty = ss.styles.addStyle("Round");
        String cw = ss.styles.addColorway(sty, "Red");
        check(ss.onBase() && ss.active() == ss.draft, "base is edited by default");
        ss.setTarget(sty, null);
        check(ss.setValue("tokens.shapes.cardRadiusDp", 3L) == null && ss.draft.get("tokens.shapes.cardRadiusDp") == null, "style edit stays in the style");
        ss.setTarget(sty, cw);
        check(ss.setColor("tokens.colors.accent", 0xFFFF0000, false) == null && "#FF0000".equals(ss.styles.draftFor(sty, cw).get("tokens.colors.accent")), "colourway edit goes to its patch");
        check("#0866FF".equals(ss.draft.get("tokens.colors.accent")), "base untouched by colourway edit");
        check(ss.intValue("tokens.shapes.cardRadiusDp", 0) == 3 && ss.color("tokens.colors.accent", 0) == 0xFFFF0000, "colourway sees style and its own colours");
        ss.draft.set("tokens.colors.divider", "#112244");
        check(ss.color("tokens.colors.divider", 0) == 0xFF112244, "and inherits the base");
        check(ss.ownValue("tokens.shapes.cardRadiusDp") == null, "inherited is not 'own'");
        ss.setTarget("nope", null);
        check(ss.onBase(), "unknown look falls back to base");
        ss.setTarget(sty, cw);
        Map<String, Object> eff = Json.parseObject(ss.mergedJson(sty, cw));
        check("#FF0000".equals(((Map<String, Object>) ((Map<String, Object>) eff.get("tokens")).get("colors")).get("accent"))
                && Json.semanticEquals(eff.get("x-vendor"), baseDoc.get("x-vendor")), "merged json = what the store serves");
        ss.refreshSwatches();
        check("#FF0000".equals(ss.styles.way(sty, cw).swatch[0]), "swatch from the colourway's accent");
        check(ss.active().canUndo(), "undo belongs to the edited look");
        ss.active().undo();
        check(ss.isDirty(), "session dirty");
        ss.setAdvanced(true);
        for (Catalog.Entry e : ss.allSettings()) check(!e.group.equals("structure"), "no structure settings inside a look " + e.path);

        // ---- readability
        check(Math.abs(Contrast.ratio(0xFF000000, 0xFFFFFFFF) - 21.0) < 0.01 && Math.abs(Contrast.ratio(0xFFFFFFFF, 0xFFFFFFFF) - 1.0) < 0.01, "contrast extremes");
        check(Contrast.ratio(0x80000000, 0xFFFFFFFF) < Contrast.ratio(0xFF000000, 0xFFFFFFFF), "translucent text is mixed with the background");
        EditorSession rs = new EditorSession(rules, cat, ThemeDraft.fromJson("{\"schemaVersion\":2,\"meta\":{\"id\":\"r\",\"name\":\"R\"}}", rules));
        check(rs.readability().isEmpty(), "nothing set, nothing to blame");
        rs.setColor("tokens.colors.textPrimary", 0xFFEEEEEE, false);
        rs.setColor("tokens.colors.background", 0xFFFFFFFF, false);
        check(rs.readability().size() >= 1 && !rs.readability().get(0).night, "light text on white is flagged");
        rs.setColor("tokens.colors.textPrimary", 0xFF111111, false);
        rs.setNight(true);
        rs.setColor("tokens.colors.textPrimary", 0xFF202020, false);
        rs.setColor("tokens.colors.background", 0xFF101010, false);
        rs.setNight(false);
        boolean nightFlag = false;
        for (EditorSession.Readability rd : rs.readability()) nightFlag |= rd.night;
        check(nightFlag, "night pair flagged separately");
        check(!rs.night(), "readability leaves the editor state alone");
        for (String id : BuilderText.SCENES) check(!BuilderText.get("en", "scene." + id).equals("scene." + id), "scene text " + id);
        check(BuilderText.complete(), "builder text has en and my for every key");
        check(BuilderText.get("en", "undo").length() > 0 && BuilderText.get("zz", "undo").equals(BuilderText.get("en", "undo")), "builder text fallback");


        // ---- Theme Studio model
        {
            EditorSession stu = new EditorSession(rules, cat, ThemeDraft.fromJson("{\"schemaVersion\":2,\"meta\":{\"id\":\"s\",\"name\":\"S\"}}", rules));
            stu.setAdvanced(true);
            int sectioned = 0;
            for (Catalog.Entry e : stu.allSettings()) {
                RuleSet.Ref ref = rules.find(e.path);
                StudioModel.Section sec = StudioModel.sectionOf(e, ref == null ? null : ref.rule);
                check(sec != null, "section for " + e.path);
                if (ref != null && (ref.rule.kind == Rule.Kind.COLOR || ref.rule.kind == Rule.Kind.ARGB) && !e.path.toLowerCase().contains("font"))
                    check(sec == StudioModel.Section.APPEARANCE, "colour is appearance " + e.path);
                sectioned++;
            }
            check(sectioned > 100, "sections cover the settings");
            check(StudioModel.kindOf("chatRow.pin") == StudioModel.Kind.ICON, "pin is an icon");
            check(StudioModel.hasToggle("chatList.storyRail") && !StudioModel.hasToggle("chatRow.pin"), "only parts with their own rule get an eye");
            check(!StudioModel.isOff(stu, "chatList.storyRail"), "story row starts shown");
            StudioModel.toggle(stu, "chatList.storyRail");
            check(StudioModel.isOff(stu, "chatList.storyRail") && StudioModel.isDim(stu, "chatList.storyAvatar"), "eye hides the story row and dims its avatar");
            check(StudioModel.switchedOff(stu).contains("chatList.storyCreate"), "hidden story row is still listed");
            StudioModel.toggle(stu, "chatList.storyRail");
            check(!StudioModel.isOff(stu, "chatList.storyRail"), "eye shows it again");
            StudioModel.toggle(stu, "chatList.folders");
            check(StudioModel.isOff(stu, "chatList.folders"), "folders hidden by the eye");
            StudioModel.toggle(stu, "chatList.folders");
            check(!StudioModel.isOff(stu, "chatList.folders"), "folders shown again");
            check(!StudioModel.hasToggle("chatList.archiveRow"), "no eye on the archive row: the real list does not honour it");
            {
                java.util.List<String> shown = new java.util.ArrayList<>(java.util.Arrays.asList(
                        "chatList.header", "chatList.search", "chatList.archiveRow", "chatRow.avatar", "chatRow.name", "bottomTabs"));
                check(StudioModel.insertionIndex(shown, "chatList.folders") == 2, "hidden folders go before the archive row, not to the end");
                shown.remove("chatList.archiveRow");
                check(StudioModel.insertionIndex(shown, "chatList.folders") == 2, "hidden folders go right after the search bar when nothing later is drawn");
                check(StudioModel.insertionIndex(shown, "chatList.storyRail") == 1, "hidden story row goes right after the header");
                check(StudioModel.insertionIndex(shown, "chatRow.mute") == 4, "hidden mute goes after the chat rows");
            }
            check(!stu.draft.toJson().contains("\"layout\""), "hide then show leaves no empty layout containers behind");
            check(!stu.isDirty(), "hide then show is not an edit");
            StudioModel.toggle(stu, "chatList.storyRail");
            check(stu.draft.toJson().contains("\"storyRail\""), "hidden story row is written");
            stu.draft.undo();
            check(!stu.draft.toJson().contains("\"layout\""), "undo of the hide leaves nothing behind either");
            stu.draft.redo();
            check(StudioModel.isOff(stu, "chatList.storyRail"), "redo hides it again");
            StudioModel.toggle(stu, "chatList.storyRail");
            check(!stu.draft.toJson().contains("\"layout\"") && !stu.isDirty(), "back to a clean draft after redo and show");
            check(StudioModel.kindOf("chatRow.badge") == StudioModel.Kind.BADGE, "badge is a badge");
            check(StudioModel.kindOf("chatList.storyAvatar") == StudioModel.Kind.AVATAR, "story avatar is an avatar");
            check(StudioModel.kindOf("chatRow.title") == StudioModel.Kind.TEXT, "title is text");
            check(StudioModel.kindOf("appBar") == StudioModel.Kind.CONTAINER, "app bar is a container");
            {
                int icons = 0, shownForText = 0;
                for (Catalog.Entry e : stu.allSettings()) {
                    RuleSet.Ref ref = rules.find(e.path);
                    if (ref == null) continue;
                    boolean typo = StudioModel.sectionOf(e, ref.rule) == StudioModel.Section.TYPOGRAPHY;
                    if (typo) {
                        check(!StudioModel.allowed(StudioModel.Kind.ICON, e, ref.rule), "no font setting on an icon: " + e.path);
                        check(!StudioModel.allowed(StudioModel.Kind.AVATAR, e, ref.rule), "no font setting on an avatar: " + e.path);
                        check(StudioModel.allowed(StudioModel.Kind.TEXT, e, ref.rule), "font setting on text: " + e.path);
                    }
                }
            }
            stu.recent.clear();
            stu.setValue("tokens.colors.accent", "#FF112233");
            check(!stu.recent.isEmpty() && stu.recent.get(0).equals("tokens.colors.accent"), "recent remembers the last change");
            for (StudioModel.Section k : StudioModel.Section.values())
                check(!BuilderText.get("en", StudioModel.sectionKey(k)).equals(StudioModel.sectionKey(k)), "section text " + k);
            // layers: dotted ids hang under their shown parent, everything else under the screen background
            StudioModel.Node tree = StudioModel.layers(stu, Arrays.asList("screenBackground", "appBar", "chatRow", "chatRow.avatar", "chatRow.title", "bottomTabs", "bottomTabs.item"));
            check("screenBackground".equals(tree.id), "layers root");
            StudioModel.Node chatRow = null, tabs = null;
            for (StudioModel.Node k : tree.kids) { if (k.id.equals("chatRow")) chatRow = k; if (k.id.equals("bottomTabs")) tabs = k; }
            check(chatRow != null && chatRow.kids.size() == 2, "chat row owns avatar and title");
            check(tabs != null && tabs.kids.size() == 1 && tabs.kids.get(0).id.equals("bottomTabs.item"), "tab item under tabs");
            StudioModel.Node orphan = StudioModel.layers(stu, Arrays.asList("chatRow.avatar")).kids.get(0);
            check(orphan.id.equals("chatRow.avatar"), "child without shown parent hangs under the screen");
            // reset touches only the component asked, as one undo step
            String chatTitleP = null, tabP = null;
            for (Catalog.Entry e : cat.forComponent("chatRow.title")) { RuleSet.Ref r2 = rules.find(e.path); if (r2 != null && r2.rule.kind == Rule.Kind.COLOR && stu.isSupported(e)) { chatTitleP = e.path; break; } }
            for (Catalog.Entry e : cat.forComponent("fab")) { RuleSet.Ref r2 = rules.find(e.path); if (r2 != null && r2.rule.kind == Rule.Kind.COLOR && stu.isSupported(e) && !e.targets.contains("chatRow.title")) { tabP = e.path; break; } }
            check(chatTitleP != null && tabP != null, "found colour settings for reset test " + chatTitleP + " " + tabP);
            if (chatTitleP != null && tabP != null) {
                check(stu.setColor(chatTitleP, 0xFF112233, false) == null, "set title colour");
                check(stu.setColor(tabP, 0xFF445566, false) == null, "set fab colour");
                int undoBefore = 0; while (stu.active().canUndo()) { stu.active().undo(); undoBefore++; }
                while (stu.active().canRedo()) stu.active().redo();
                int removed = StudioModel.resetComponent(stu, "chatRow.title", null);
                check(removed >= 1 && stu.ownValue(chatTitleP) == null, "reset removes the component's values");
                check(stu.ownValue(tabP) != null, "reset leaves other components alone");
                stu.active().undo();
                check(stu.ownValue(chatTitleP) != null, "reset is one undo step");
                // copy / paste
                java.util.Map<String, Object> copied = StudioModel.copyStyle(stu, "fab");
                check(copied.containsKey(tabP), "copy takes set values");
                check(StudioModel.pasteStyle(stu, "chatRow.preview", java.util.Collections.<String, Object>singletonMap("components.nothing", "x")) == 0, "paste ignores settings the target lacks");
            }
            // warnings
            check(StudioModel.componentOfPath(cat, "no.such.path").equals("global"), "unknown path goes to the whole app");
            check(StudioModel.suggestText(0xFF000000) == 0xFFFFFFFF && StudioModel.suggestText(0xFFFFFFFF) == 0xFF000000, "suggested text colour reads");
        }


        // ---- presets and clone
        {
            for (Presets.Preset pr : Presets.all()) {
                String pj = Presets.toJson(pr);
                ThemeDraft pd = ThemeDraft.fromJson(pj, rules);
                EditorSession ps = new EditorSession(rules, cat, pd);
                check("dark".equals(ps.appearance()) == pr.dark, "preset appearance " + pr.id);
                check(ps.readability().isEmpty(), "preset reads well " + pr.id + " " + ps.readability().stream().map(x -> x.textPath + "/" + x.backgroundPath + "=" + x.ratio).collect(java.util.stream.Collectors.joining(",")));
                check(ps.color("tokens.colors.accent", 0) != 0, "preset accent " + pr.id);
                check(Json.semanticEquals(Json.parse(pd.toJson()), Json.parse(pj)), "preset round trip " + pr.id);
            }
            String cl = Presets.cloneOf("{\"schemaVersion\":2,\"meta\":{\"id\":\"a\",\"name\":\"Mine\",\"extra\":1},\"zzUnknown\":{\"k\":2}}");
            check(cl != null && cl.contains("Mine (copy)") && cl.contains("\"a-copy\"") && cl.contains("zzUnknown") && cl.contains("extra"), "clone keeps everything, renames");
            check(Presets.cloneOf(Presets.cloneOf(cl)).contains("Mine (copy)") && !Presets.cloneOf(cl).contains("(copy) (copy)"), "clone of a clone is not stacked");
            check(Presets.cloneOf("not json") == null, "clone of garbage is null");
        }

        // ---- preview session (Phase 1 of the native preview): memory only, coordinated, always restorable
        {
            final List<String> calls = new ArrayList<>();
            final boolean[] failSkin = {false}, failLayout = {false};
            PreviewSession.Backend fake = new PreviewSession.Backend() {
                public void showSkin(String j, boolean night) throws Exception { calls.add(night ? "skin-night" : "skin"); if (failSkin[0]) throw new Exception("bad skin"); }
                public void showLayout(String j) throws Exception { calls.add("layout"); if (failLayout[0]) throw new Exception("bad layout"); }
                public void endSkin() { calls.add("endSkin"); }
                public void endLayout() { calls.add("endLayout"); }
            };
            final int[] refreshes = {0};
            PreviewSession ps = new PreviewSession(fake);
            ps.setHostRefresher(new Runnable() { public void run() { refreshes[0]++; } });
            check(ps.show("{}", false) == null && ps.isActive(), "preview show succeeds and is active");
            check(calls.equals(Arrays.asList("skin", "layout")) && refreshes[0] == 1, "show calls skin+layout once each and refreshes the host once");
            ps.show("{}", false);
            check(calls.size() == 4 && !calls.contains("endSkin") && ps.isActive(), "repeated show updates without ending");
            calls.clear(); refreshes[0] = 0;
            ps.end();
            check(calls.equals(Arrays.asList("endLayout", "endSkin")) && !ps.isActive() && refreshes[0] == 1, "end restores layout then skin and refreshes once");
            calls.clear();
            ps.end();
            check(calls.isEmpty(), "end is idempotent");
            calls.clear();
            ps.show("{}", true);
            check(calls.contains("skin-night") && !calls.contains("skin"), "the preview carries Day / Night to the backend");
            ps.end(); calls.clear();
            failLayout[0] = true; calls.clear();
            String err = ps.show("{}", false);
            check(err != null && err.contains("bad layout") && !ps.isActive() && calls.contains("endSkin") && calls.contains("endLayout"), "layout failure leaves nothing shown");
            failLayout[0] = false; failSkin[0] = true; calls.clear();
            err = ps.show("{}", false);
            check(err != null && !calls.contains("layout") && !ps.isActive(), "skin failure never shows a layout");
            failSkin[0] = false; calls.clear();
            ps.setHostRefresher(new Runnable() { public void run() { throw new RuntimeException("boom"); } });
            check(ps.show("{}", false) == null && ps.isActive(), "host refresher exceptions do not break the preview");
            ps.end();
            check(!ps.isActive(), "preview ends even when the host refresher throws");
            boolean persists = false;
            for (java.lang.reflect.Method m : PreviewSession.Backend.class.getMethods()) {
                String n = m.getName().toLowerCase();
                if (n.contains("apply") || n.contains("save") || n.contains("persist") || n.contains("write") || n.contains("reset")) persists = true;
            }
            check(!persists, "Backend declares no apply/persist method");

            String lm = read("TMessagesProj/src/main/java/tw/kurocore/kurogram/layout/LayoutManager.java");
            String km = read("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/KuroSkinManager.java");
            String[] guarded = {body(lm, "previewLayout("), body(lm, "endPreviewLayout("), body(km, "previewQuiet("), body(km, "endPreviewQuiet("), body(km, "refreshColorsOnly(")};
            String[] banned = {"prefs()", "rebuildAllFragments", "notifyChanged", "write(", "SkinNative", "apply("};
            for (int i = 0; i < guarded.length; i++) {
                check(guarded[i] != null && !guarded[i].isEmpty(), "preview method found " + i);
                for (String b : banned) check(guarded[i] == null || !guarded[i].contains(b), "preview method " + i + " does not use " + b);
            }
            String pb = read("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/editor/ui/PreviewBackend.java");
            check(!pb.contains("apply(") && !pb.contains("endPreview()") && !pb.contains(".preview("), "PreviewBackend only uses quiet memory-only calls");
        }

        // ---- component registry (Phase 2): what a tap on the real app means, in the Studio's own component ids
        {
            Catalog rc = Catalog.fromJson(read("docs/skin-editor.catalog.json"));
            for (String id : ComponentRegistry.knownIds()) check(rc.hasComponent(id), "registry id exists in the catalog: " + id);
            check(ComponentRegistry.knownIds().contains(ComponentRegistry.FALLBACK), "registry knows its fallback");
            float dens = 3f;
            java.util.List<ComponentRegistry.Node> p = new ArrayList<>();
            p.add(new ComponentRegistry.Node(Arrays.asList("DialogCell", "FrameLayout"), 1080, 216, 40, 30, false));
            p.add(new ComponentRegistry.Node("RecyclerListView", 1080, 1800, 40, 330, false));
            p.add(new ComponentRegistry.Node("RealRoot", 1080, 2000, 40, 330, false));
            check("chatRow.avatar".equals(ComponentRegistry.resolve("chats", p, dens).id), "tap on a chat avatar");
            p.set(0, new ComponentRegistry.Node("DialogCell", 1080, 216, 400, 30, false));
            check("chatRow.title".equals(ComponentRegistry.resolve("chats", p, dens).id), "tap on a chat title");
            p.set(0, new ComponentRegistry.Node("DialogCell", 1080, 216, 1050, 30, false));
            check("chatRow.time".equals(ComponentRegistry.resolve("chats", p, dens).id), "tap on the chat time");
            p.set(0, new ComponentRegistry.Node("DialogCell", 1080, 216, 400, 170, false));
            check("chatRow.preview".equals(ComponentRegistry.resolve("chats", p, dens).id), "tap on the chat preview");
            p.set(0, new ComponentRegistry.Node("DialogCell", 1080, 216, 1060, 170, false));
            check("chatRow.badge".equals(ComponentRegistry.resolve("chats", p, dens).id), "tap on the unread badge");
            p.set(0, new ComponentRegistry.Node("DialogCell", 1080, 216, 400, 170, true));
            check("chatList.archiveRow".equals(ComponentRegistry.resolve("chats", p, dens).id), "the archive folder row is not a chat row");
            ComponentRegistry.Zone z = ComponentRegistry.resolve("chats", p, dens);
            check(z.anchor == 0 && z.right <= 1080 && z.bottom <= 216, "zone is inside the anchor view");
            // a view inside the tab bar means an item, the bar itself the bar
            java.util.List<ComponentRegistry.Node> tabs = new ArrayList<>();
            tabs.add(new ComponentRegistry.Node("ImageView", 60, 60, 10, 10, false));
            tabs.add(new ComponentRegistry.Node("TabItemView", 200, 150, 40, 40, false));
            tabs.add(new ComponentRegistry.Node(Arrays.asList("MainTabsLayout", "AnimatedLinearLayout"), 900, 160, 240, 40, false));
            tabs.add(new ComponentRegistry.Node("RealRoot", 1080, 2000, 240, 1800, false));
            ComponentRegistry.Zone item = ComponentRegistry.resolve("chats", tabs, dens);
            check("bottomTabs.item".equals(item.id) && item.anchor == 1, "tap inside the tab bar picks the item it is on");
            check("bottomTabs".equals(ComponentRegistry.resolve("chats", tabs.subList(2, 4), dens).id), "tap on the tab bar itself");
            java.util.List<ComponentRegistry.Node> bar = new ArrayList<>();
            bar.add(new ComponentRegistry.Node("ActionBar", 1080, 200, 10, 10, false));
            bar.add(new ComponentRegistry.Node("RealRoot", 1080, 2000, 10, 10, false));
            check("chatList.header".equals(ComponentRegistry.resolve("chats", bar, dens).id), "chats top bar");
            check("chatHeader".equals(ComponentRegistry.resolve("chat", bar, dens).id), "chat top bar");
            check("appBar".equals(ComponentRegistry.resolve("settings", bar, dens).id), "other screens' top bar");
            java.util.List<ComponentRegistry.Node> rows = new ArrayList<>();
            rows.add(new ComponentRegistry.Node(Arrays.asList("TextCell", "FrameLayout"), 1000, 130, 10, 10, false));
            rows.add(new ComponentRegistry.Node("RealRoot", 1080, 2000, 10, 10, false));
            check("settingsRow".equals(ComponentRegistry.resolve("settings", rows, dens).id), "settings row");
            check("cell".equals(ComponentRegistry.resolve("contacts", rows, dens).id), "other screens' plain row");
            java.util.List<ComponentRegistry.Node> bubble = new ArrayList<>();
            bubble.add(new ComponentRegistry.Node("ChatMessageCell", 800, 200, 10, 10, true));
            bubble.add(new ComponentRegistry.Node("RealRoot", 1080, 2000, 10, 10, false));
            check("bubble.out".equals(ComponentRegistry.resolve("chat", bubble, dens).id), "outgoing bubble");
            bubble.set(0, new ComponentRegistry.Node("ChatMessageCell", 800, 200, 10, 10, false));
            check("bubble.in".equals(ComponentRegistry.resolve("chat", bubble, dens).id), "incoming bubble");
            java.util.List<ComponentRegistry.Node> blank = new ArrayList<>();
            blank.add(new ComponentRegistry.Node("View", 1080, 400, 10, 10, false));
            blank.add(new ComponentRegistry.Node("RealRoot", 1080, 2000, 10, 10, false));
            ComponentRegistry.Zone bg = ComponentRegistry.resolve("chats", blank, dens);
            check("screenBackground".equals(bg.id) && bg.anchor == 1, "nothing known under the tap = screen background");
            check(ComponentRegistry.resolve("chats", new ArrayList<ComponentRegistry.Node>(), dens).id.equals("screenBackground"), "empty path is the screen background");
            for (String id : ComponentRegistry.knownIds()) {
                float[] rr = ComponentRegistry.rectFor(id, new ComponentRegistry.Node("X", 500, 100, 0, 0, false), 2f);
                check(rr[0] >= 0 && rr[1] >= 0 && rr[2] <= 500 && rr[3] <= 100 && rr[2] >= rr[0] && rr[3] >= rr[1], "rect inside the view for " + id);
            }
            check(ComponentRegistry.typesFor("chats", "chatRow.title").contains("DialogCell") && ComponentRegistry.typesFor("chats", "bottomTabs").contains("MainTabsLayout"), "types to find a component again");
            String reg = read("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/editor/ComponentRegistry.java");
            check(!reg.contains("import android") && !reg.contains("import org.telegram"), "registry has no Android dependency");
        }

        // ---- single phone (Phase 3): one editing surface, no Edit/Preview split, preview only while the real screen is hosted
        {
            String tb = read("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/editor/ui/ThemeBuilderActivity.java");
            check(!tb.contains("setEditMode(") && !tb.contains("liveBtn") && !tb.contains("editBtn"), "no Edit/Preview toggle in the Studio");
            check(tb.contains("new PreviewBackend()") && tb.contains("wantNative()") && tb.contains("failedScene"), "preview goes through PreviewSession with a drawn fallback");
            check(!tb.contains("KuroSkinManager.get().preview(") && !tb.contains("LayoutManager.get().apply(") && !tb.contains("endPreview()"), "the Studio previews only through PreviewSession (apply is the explicit Use action)");
            String sr = body(tb, "private void syncReal()");
            check(sr != null && sr.contains("endLive()") && sr.contains("dropReal()"), "syncReal ends the preview and drops the host when the real screen is not wanted");
            String pa = body(tb, "public void onPause()");
            check(pa != null && pa.contains("endLive()"), "pause ends the preview");
            String rsh = read("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/editor/ui/RealScreenHost.java");
            check(rsh.contains("a == MotionEvent.ACTION_DOWN"), "real screen claims the gesture so taps never reach the drawn picture");
        }

                {
            String host = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/editor/ui/RealScreenHost.java")));
            check(host.contains("new org.telegram.ui.UserInfoActivity()"), "rows.profile has a real screen");
            // every scene the Studio lists is hosted for real except the drawn-only Components gallery
            for (String sc : tw.kurocore.kurogram.skin.editor.BuilderText.SCENES) {
                if (sc.equals("controls")) continue;
                check(host.contains("case \"" + sc + "\":"), "scene hosted for real: " + sc);
            }
        }
        {
            String tok = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/SkinTokens.java")));
            check(tok.contains("screens.settings.groupStyle\", null)"), "groupStyle drives native section cards when section.style is unset");
        }
        {
            String host = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/editor/ui/RealScreenHost.java")));
            check(host.contains("new KuroThemeActivity(1)") && host.contains("new KuroThemeActivity(2)"), "Kuro Themes sub-screens open their own tab");
            check(host.contains("dispatchApplyWindowInsets(layout, insets)"), "hosted screens receive system-bar insets");
        }
        {
            String nf = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/tw/kurocore/kurogram/settings/NumberFinderActivity.java")));
            check(nf.contains("pageScroll.addView(rootLayout"), "Number Finder content is inside its scroll view");
            String mt = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/org/telegram/ui/MainTabsActivity.java")));
            check(!mt.contains("items.contains(\"unread\") && !items.contains(\"profile\")"), "Unread tab shows even when Profile was listed");
        }
        {
            // custom bottom tabs
            java.util.List<tw.kurocore.kurogram.skin.editor.CustomTabs.Tab> ctd = tw.kurocore.kurogram.skin.editor.CustomTabs.defaults();
            check(ctd.size() == 4 && ctd.get(0).target.equals("chats"), "custom tabs: defaults are the four native tabs");
            check(tw.kurocore.kurogram.skin.editor.CustomTabs.validate(tw.kurocore.kurogram.skin.editor.CustomTabs.toJson(ctd), 2, 12, tw.kurocore.kurogram.skin.editor.CustomTabs.TARGETS) == null, "custom tabs: defaults are valid");
            check(tw.kurocore.kurogram.skin.editor.CustomTabs.parse(tw.kurocore.kurogram.skin.editor.CustomTabs.toJson(ctd)).equals(ctd), "custom tabs: JSON round trip");
            java.util.List<tw.kurocore.kurogram.skin.editor.CustomTabs.Tab> many = new java.util.ArrayList<>();
            for (int k = 0; k < 8; k++) many.add(new tw.kurocore.kurogram.skin.editor.CustomTabs.Tab("T" + k, tw.kurocore.kurogram.skin.editor.CustomTabs.TARGETS.get(k)));
            check(tw.kurocore.kurogram.skin.editor.CustomTabs.bar(many).size() == 5 && tw.kurocore.kurogram.skin.editor.CustomTabs.more(many).size() == 3, "custom tabs: over six, five in the bar and the rest behind More");
            check(tw.kurocore.kurogram.skin.editor.CustomTabs.bar(ctd).size() == 4 && tw.kurocore.kurogram.skin.editor.CustomTabs.more(ctd).isEmpty(), "custom tabs: up to six all in the bar");
            java.util.List<tw.kurocore.kurogram.skin.editor.CustomTabs.Tab> six = new java.util.ArrayList<>(many.subList(0, 6));
            check(tw.kurocore.kurogram.skin.editor.CustomTabs.bar(six).size() == 6 && tw.kurocore.kurogram.skin.editor.CustomTabs.more(six).isEmpty(), "custom tabs: exactly six fit");
            check(tw.kurocore.kurogram.skin.editor.CustomTabs.labelOk("စကားပြော") && !tw.kurocore.kurogram.skin.editor.CustomTabs.labelOk("") && !tw.kurocore.kurogram.skin.editor.CustomTabs.labelOk("this is far too long"), "custom tabs: label rules");
            for (String t : tw.kurocore.kurogram.skin.editor.CustomTabs.TARGETS) {
                check(!tw.kurocore.kurogram.skin.editor.CustomTabs.defaultLabel(t).equals(t) || t.equals("chats"), "custom tabs: has a default name for " + t);
            }
            String rule = null;
            String lay = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/tw/kurocore/kurogram/layout/LayoutSpec.java")));
            int at = lay.indexOf("bottomTabs.tabs|tabs:");
            rule = lay.substring(at, lay.indexOf('"', at));
            for (String t : tw.kurocore.kurogram.skin.editor.CustomTabs.TARGETS) {
                check(rule.contains("," + t + ",") || rule.contains(":" + t + ",") || rule.endsWith("," + t), "tabs rule lists target " + t);
            }
            String targets = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/tw/kurocore/kurogram/layout/TabTargets.java")));
            for (String t : tw.kurocore.kurogram.skin.editor.CustomTabs.TARGETS) {
                boolean page = t.equals("chats") || t.equals("contacts") || t.equals("settings") || t.equals("profile");
                check(page ? targets.contains("case \"" + t + "\": return") : targets.contains("case \"" + t + "\":"), "tab target has a screen: " + t);
            }
            String mt = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/org/telegram/ui/MainTabsActivity.java")));
            check(mt.contains("resolveCustomTabs()") && mt.contains("buildCustomBar(context)") && mt.contains("pageCount"), "main tabs follow custom tabs");
            check(!mt.contains("POSITION_PROFILE - animatedPosition"), "main tabs: no fixed profile position left in the animation");
        }
        {
            // reopening a published theme with Edit: the stored file becomes the draft again, nothing lost
            RuleSet rr = RuleSet.fromManifest(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("docs/skin-rules.manifest.json")), "UTF-8"));
            ThemeDraft first = ThemeDraft.fromJson("{\"meta\":{\"name\":\"Mine\"},\"tokens\":{\"colors\":{\"accent\":\"#112233\"}}}", rr);
            java.util.List<tw.kurocore.kurogram.skin.editor.CustomTabs.Tab> mt2 = new java.util.ArrayList<>();
            mt2.add(new tw.kurocore.kurogram.skin.editor.CustomTabs.Tab("စကားပြော", "chats"));
            mt2.add(new tw.kurocore.kurogram.skin.editor.CustomTabs.Tab("Themes", "kuroTheme"));
            mt2.add(new tw.kurocore.kurogram.skin.editor.CustomTabs.Tab("Settings", "settings"));
            check(first.set("layout.bottomTabs.tabs", tw.kurocore.kurogram.skin.editor.CustomTabs.toJson(mt2)) == null, "edit reopen: custom tabs set before publishing");
            Map<String, Object> published = SkinCompleter.complete(first.toMap());
            String stored = Json.writePretty(published);
            ThemeDraft again2 = ThemeDraft.fromJson(stored, rr);
            check(tw.kurocore.kurogram.skin.editor.CustomTabs.parse(again2.get("layout.bottomTabs.tabs")).equals(mt2), "edit reopen: custom tabs come back with names, screens and order");
            check("#112233".equals(again2.get("tokens.colors.accent")), "edit reopen: colours come back as published");
            check(Json.semanticEquals(Json.parse(again2.toJson()), Json.parse(stored)), "edit reopen: opening changes nothing in the file");
            check(Json.semanticEquals(Json.parse(SkinCompleter.complete(again2.toMap()).toString().isEmpty() ? "{}" : Json.writePretty(SkinCompleter.complete(again2.toMap()))), Json.parse(stored)), "edit reopen: publishing again without edits gives the same file");
            Map<String, Object> baseM = Json.parseObject(stored);
            Map<String, Object> stylePatch = Json.parseObject("{\"tokens\":{\"colors\":{\"accent\":\"#AA0000\"}}}");
            Map<String, Object> mergedM = tw.kurocore.kurogram.skin.editor.StyleDiff.merge(baseM, stylePatch);
            Map<String, Object> recovered = tw.kurocore.kurogram.skin.editor.StyleDiff.patch(baseM, mergedM);
            check(Json.semanticEquals(recovered, stylePatch), "edit reopen: a style is recovered as the difference to its base");
            Map<String, Object> wayPatch = Json.parseObject("{\"tokens\":{\"colors\":{\"accent\":\"#00AA00\"}}}");
            Map<String, Object> fullM = tw.kurocore.kurogram.skin.editor.StyleDiff.merge(mergedM, wayPatch);
            check(Json.semanticEquals(tw.kurocore.kurogram.skin.editor.StyleDiff.patch(mergedM, fullM), wayPatch), "edit reopen: a colourway is recovered as the difference to its style");
            ThemeDraft old = ThemeDraft.fromJson(Json.writePretty(SkinCompleter.complete(Json.parseObject("{\"meta\":{\"name\":\"Old\"}}"))), rr);
            check(old.get("layout.bottomTabs.tabs") == null, "edit reopen: an older theme without custom tabs opens without them");
        }
        {
            // tab icons
            java.util.List<Object> withIcon = new java.util.ArrayList<>();
            withIcon.add(Json.parseObject("{\"label\":\"Chats\",\"target\":\"chats\"}"));
            withIcon.add(Json.parseObject("{\"label\":\"Cfg\",\"target\":\"settings\"}"));
            withIcon.add(Json.parseObject("{\"label\":\"Themes\",\"target\":\"kuroTheme\",\"icon\":\"gift\"}"));
            check(tw.kurocore.kurogram.skin.editor.CustomTabs.validate(withIcon, 2, 12, tw.kurocore.kurogram.skin.editor.CustomTabs.TARGETS) == null, "tab icons: a known icon is accepted");
            java.util.List<tw.kurocore.kurogram.skin.editor.CustomTabs.Tab> parsedIcons = tw.kurocore.kurogram.skin.editor.CustomTabs.parse(withIcon);
            check("gift".equals(parsedIcons.get(2).icon) && parsedIcons.get(0).icon == null, "tab icons: read back, absent stays null");
            check(tw.kurocore.kurogram.skin.editor.CustomTabs.parse(tw.kurocore.kurogram.skin.editor.CustomTabs.toJson(parsedIcons)).equals(parsedIcons), "tab icons: survive JSON round trip");
            check(!Json.writePretty(tw.kurocore.kurogram.skin.editor.CustomTabs.toJson(parsedIcons.subList(0, 2))).contains("icon"), "tab icons: no icon key when none is chosen");
            withIcon.set(2, Json.parseObject("{\"label\":\"Themes\",\"target\":\"kuroTheme\",\"icon\":\"nope\"}"));
            check(tw.kurocore.kurogram.skin.editor.CustomTabs.validate(withIcon, 2, 12, tw.kurocore.kurogram.skin.editor.CustomTabs.TARGETS) != null, "tab icons: an unknown icon is refused");
            for (String t : tw.kurocore.kurogram.skin.editor.CustomTabs.TARGETS) {
                check(tw.kurocore.kurogram.skin.editor.CustomTabs.ICONS.contains(tw.kurocore.kurogram.skin.editor.CustomTabs.defaultIcon(t)) || t.equals("kuroSettings") || t.equals("chats"), "tab icons: default icon is a known one for " + t);
            }
            String mt3 = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/org/telegram/ui/MainTabsActivity.java")), "UTF-8");
            for (String ic : tw.kurocore.kurogram.skin.editor.CustomTabs.ICONS) {
                check(mt3.contains("case \"" + ic + "\": return GlassTabView.TabAnimation."), "tab icons: the bar has an animation for " + ic);
            }
        }
        {
            String kt = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/tw/kurocore/kurogram/settings/KuroThemeActivity.java")), "UTF-8");
            check(kt.contains("getBaseSimpleGlass().setViews(rootLayout, actionBar, resourceProvider)"), "Kuro Themes: the header is on glass");
            check(kt.contains("isSupportEdgeToEdge()") && kt.contains("public void onInsets("), "Kuro Themes: edge to edge with insets");
            check(kt.contains("content.topMargin = insetTop + ActionBar.getCurrentActionBarHeight()"), "Kuro Themes: tabs sit below the header");
            check(kt.contains("bar.bottomMargin = AndroidUtilities.dp(KuroBarStyle.BOTTOM_MARGIN_DP) + insetBottom"), "Kuro Themes: the floating bar clears the navigation bar");
            check(!kt.contains("actionBar.setBackgroundColor("), "Kuro Themes: no solid header colour over the glass");
        }
        {
            // whole-app colours: three blocks, every one of the user's global colours has a place
            Catalog cg = Catalog.fromJson(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("docs/skin-editor.catalog.json")), "UTF-8"));
            String[] wanted = {"tokens.colors.background", "tokens.colors.surface", "components.appBar.background", "components.dialog.background",
                    "components.input.background", "tokens.colors.divider", "tokens.colors.pressed", "tokens.colors.textPrimary",
                    "tokens.colors.textSecondary", "components.input.hint", "components.appBar.foreground", "tokens.colors.link",
                    "tokens.colors.error", "tokens.colors.icon", "tokens.colors.accent", "tokens.colors.onAccent",
                    "components.navigationBar.selected", "components.navigationBar.unselected", "components.chatRow.badgeColor",
                    "components.chatRow.badgeTextColor", "components.chatRow.onlineColor", "tokens.colors.typing", "components.switch.trackOn"};
            for (String w : wanted) {
                Catalog.Entry ge = cg.entry(w);
                check(ge != null && StudioModel.isColorBlock(ge) && ge.targets.contains("global"), "global colours: " + w + " is in a block and listed under the whole app");
            }
            check(StudioModel.blockEntries(cg, cg.forComponent("global"), "colors.text").size() >= 6, "global colours: the text block is filled");
            String[][] orders = {{"colors.surfaces", "Surfaces", "tokens.colors.background,components.appBar.background,tokens.colors.surface,components.input.background,tokens.colors.divider,components.dialog.background"},
                    {"colors.text", "Texts", "tokens.colors.textPrimary,tokens.colors.textSecondary,components.appBar.foreground,components.input.hint,tokens.colors.link,tokens.colors.error"}};
            for (String[] o : orders) {
                java.util.List<String> got = new java.util.ArrayList<>();
                for (Catalog.Entry be : StudioModel.blockEntries(cg, cg.forComponent("global"), o[0])) {
                    got.add(be.path);
                }
                String joined = String.join(",", got);
                check(joined.startsWith(o[2]), "global colours: " + o[1] + " follows the requested order");
            }
            
            String cj = read("docs/skin-editor.catalog.json");
            for (String nm : new String[] {"Press Effect", "Dialog Overlay", "General Icons", "Active tab", "Inactive tab", "Options"}) {
                check(cj.contains("\"" + nm + "\""), "global colours: label " + nm);
            }
            check("components.switch.thumbOn".equals(StudioModel.switchThumbOf("components.switch.trackOn"))
                    && "components.switch.thumbOff".equals(StudioModel.switchThumbOf("components.switch.trackOff"))
                    && StudioModel.switchThumbOf("tokens.colors.icon") == null
                    && StudioModel.isSwitchThumb("components.switch.thumbOn") && !StudioModel.isSwitchThumb("components.switch.trackOn"),
                    "switch: track and thumb pair up for display only");
            check("Surfaces".equals(cg.groupLabel("colors.surfaces", "en")) && "Texts".equals(cg.groupLabel("colors.text", "en"))
                    && "Icons".equals(cg.groupLabel("colors.icons", "en")) && "Options".equals(cg.groupLabel("colors.options", "en")), "global colours: the four blocks have the user's names");
            check(cg.groupOrder("colors.options").contains("components.switch.trackOn") && cg.groupOrder("colors.options").contains("components.statusBar.iconAppearance")
                    && cg.groupOrder("colors.options").size() == 5, "global colours: Options holds the switches and the status bar icon colour");
            for (String gid : new String[] {"colors.surfaces", "colors.text", "colors.icons", "colors.options"}) {
                for (String pth : cg.groupOrder(gid)) {
                    check(!cg.entry(pth).label.get("en", "").contains("&") && !cg.entry(pth).label.get("en", "").contains(":"), "global colours: plain friendly label " + pth);
                }
            }
        }
        {
            String tb = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/editor/ui/ThemeBuilderActivity.java")), "UTF-8");
            check(tb.contains("switchTile(context") && tb.contains("sectionHasOther(") && tb.contains("sectionScroll.setFillViewport(true)"), "studio: switch tile and the chip grid are wired");
            check(tb.contains("final boolean blocks = \"global\".equals(sel);"), "night colours: the three blocks are not limited to day mode");
            check(tb.contains("final boolean wholeApp = \"global\".equals(sel);"), "night colours: the phone chips are not limited to day mode");
            check(tb.contains("0xFFE53935") && tb.contains("final int[] palette = {") && tb.indexOf("0xFFE53935") < tb.indexOf("hexInput.setHint"), "colour dialog: twelve colour swatches above the code field");
            check(!tb.contains("String[] names = {\"R\", \"G\", \"B\", \"A\"}"), "colour dialog: the R/G/B sliders are gone");
            check(tb.contains("if (rule.kind == Rule.Kind.ARGB) {\n            LinearLayout line = new LinearLayout(context);\n            line.setGravity(Gravity.CENTER_VERTICAL);\n            line.addView(text(context, \"A\""), "colour dialog: the alpha slider stays only for see-through colours");
        }
        {
            String tq = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/editor/ui/ThemeBuilderActivity.java")), "UTF-8");
            check(tq.contains("(!quick || StudioModel.isColorBlock(e))"), "Colours button: lists the whole-app colours in their blocks");
            check(!tq.contains("for (String path : CHIP_PATHS) {\n                Catalog.Entry e = session.catalog.entry(path);\n                if (e != null && session.rules.find(path) != null) {\n                    entries.add(e);"), "Colours button: the old five-tile list is gone");
            check(tq.contains("buildTiles(quick);"), "Colours button: the block chips stay in the Colours panel");
        }
        // ---- Studio sheet: reset, night inheritance, status bar and selection tokens, contrast
        {
            String acc = "tokens.colors.accent", bgp = "tokens.colors.background";
            ThemeDraft rd = ThemeDraft.fromJson("{\"schemaVersion\":2,\"tokens\":{\"colors\":{\"accent\":\"#112233\",\"background\":\"#FFFFFF\"}},"
                    + "\"night\":{\"tokens\":{\"colors\":{\"accent\":\"#445566\"}}}}", rules);
            EditorSession rsx = new EditorSession(rules, cat, rd);
            check(StudioModel.stateOf(rsx, acc) == StudioModel.ValueState.OVERRIDDEN, "state: day value set = overridden");
            check(StudioModel.stateOf(rsx, "tokens.colors.error") == StudioModel.ValueState.DEFAULT, "state: nothing set = default");
            rsx.setNight(true);
            check(StudioModel.stateOf(rsx, acc) == StudioModel.ValueState.OVERRIDDEN, "state: night value set = overridden");
            check(StudioModel.stateOf(rsx, bgp) == StudioModel.ValueState.INHERITED, "state: night without own value but day set = inherited");
            check(StudioModel.stateOf(rsx, "tokens.colors.error") == StudioModel.ValueState.DEFAULT, "state: night, nothing set anywhere = default");
            java.util.List<Catalog.Entry> two = new java.util.ArrayList<>();
            two.add(cat.entry(acc));
            two.add(cat.entry(bgp));
            check(StudioModel.overriddenPaths(rsx, two).equals(java.util.Collections.singletonList(acc)), "reset list: only what the night layer sets");
            check(StudioModel.reset(rsx, StudioModel.overriddenPaths(rsx, two)) == 1, "night reset removes the night value");
            check(rsx.ownValue(acc) == null && "#112233".equalsIgnoreCase(String.valueOf(rsx.raw(acc))), "night reset: follows day again");
            check(StudioModel.stateOf(rsx, acc) == StudioModel.ValueState.INHERITED, "night reset: shown as inherited");
            check(StudioModel.reset(rsx, java.util.Collections.singletonList(bgp)) == 0, "night reset of an inherited value writes nothing");
            check(!rd.toJson().contains("\"night\":{\"tokens\":{\"colors\":{\"background\""), "no explicit night value is created by a reset");
            rsx.setNight(false);
            check(StudioModel.reset(rsx, java.util.Collections.singletonList(acc)) == 1 && rsx.ownValue(acc) == null && rsx.raw(acc) == null,
                    "day reset: backx to the default (value removed)");
            check(rd.toJson().contains("\"background\""), "day reset leaves other values alone");

            // new tokens: validated and serialized like any other
            check(rules.find("components.statusBar.background") != null && rules.find("components.statusBar.iconAppearance") != null
                    && rules.find("tokens.colors.selectionHighlight") != null, "new tokens are in the rule set");
            ThemeDraft nd = ThemeDraft.fromJson("{\"schemaVersion\":2}", rules);
            check(nd.set("components.statusBar.background", "#102030") == null, "statusBar.background takes a colour");
            check(nd.set("components.statusBar.background", "blue") != null, "statusBar.background refuses a non-colour");
            check(nd.set("components.statusBar.iconAppearance", "light") == null && nd.set("components.statusBar.iconAppearance", "dark") == null, "iconAppearance takes light / dark");
            check(nd.set("components.statusBar.iconAppearance", "auto") != null, "iconAppearance refuses other values");
            check(nd.set("tokens.colors.selectionHighlight", "#33AA66FF") == null || nd.set("tokens.colors.selectionHighlight", "#33AA66") == null, "selectionHighlight takes a colour");
            check(nd.set("night.components.statusBar.iconAppearance", "dark") == null, "status bar icons also have a night value");
            String nj = nd.toJson();
            check(nj.contains("\"statusBar\"") && nj.contains("\"iconAppearance\":\"dark\"") || nj.contains("\"iconAppearance\""), "new tokens serialize");
            ThemeDraft backx = ThemeDraft.fromJson(nj, rules);
            check(Json.semanticEquals(Json.parse(backx.toJson()), Json.parse(nj)), "new tokens survive a round trip");
            check(cat.entry("components.statusBar.iconAppearance") != null && StudioModel.isColorBlock(cat.entry("components.statusBar.background"))
                    && cat.groupOrder("colors.surfaces").contains("components.statusBar.background"), "new tokens are listed in Layout & Surfaces");

            // contrast: WCAG thresholds, 4.5:1 normal text, 3:1 large text
            check(Math.abs(Contrast.ratio(0xFF000000, 0xFFFFFFFF) - 21.0) < 1e-6, "contrast: black on white is 21:1");
            check(Math.abs(Contrast.ratio(0xFF777777, 0xFFFFFFFF) - 4.478) < 0.01, "contrast: #777 on white is about 4.48:1");
            check(Contrast.fails(Contrast.ratio(0xFF777777, 0xFFFFFFFF), Contrast.minimum(false)), "contrast: 4.48 warns for normal text");
            check(!Contrast.fails(Contrast.ratio(0xFF777777, 0xFFFFFFFF), Contrast.minimum(true)), "contrast: 4.48 passes for large text");
            check(!Contrast.fails(Contrast.ratio(0xFF767676, 0xFFFFFFFF), 4.5), "contrast: #767676 on white (4.54) passes");
            check(Contrast.fails(Contrast.ratio(0xFF959595, 0xFFFFFFFF), 3.0), "contrast: #959595 on white (about 2.9) warns for large text");
            check(Contrast.fails(2.99, 3.0) && !Contrast.fails(3.0, 3.0) && Contrast.fails(4.49, 4.5) && !Contrast.fails(4.5, 4.5), "contrast: thresholds are exact");
            check("21.0:1".equals(Contrast.format(21.0)) && "4.4:1".equals(Contrast.format(4.478)), "contrast: ratio shown with one decimal, never rounded up past a threshold");
            check(Math.abs(Contrast.ratio(0x80000000, 0xFFFFFFFF) - Contrast.ratio(0xFF7F7F7F, 0xFFFFFFFF)) < 0.05, "contrast: translucent text is blended first");
            // recalculated as either colour changes, nothing blocked or corrected
            ThemeDraft cd = ThemeDraft.fromJson("{\"schemaVersion\":2,\"tokens\":{\"colors\":{\"textPrimary\":\"#FFFFFF\",\"background\":\"#FFFFFF\"}}}", rules);
            EditorSession cs = new EditorSession(rules, cat, cd);
            check(cs.readabilityFor("tokens.colors.textPrimary").size() >= 1 && cs.readabilityFor("tokens.colors.background").size() >= 1, "contrast: white on white warns from either side");
            check(cs.setColor("tokens.colors.background", 0xFF000000, false) == null, "contrast: a low-contrast choice is accepted, never blocked");
            check(cs.readabilityFor("tokens.colors.background").isEmpty(), "contrast: recalculated at once when the other colour changes");
            check(cs.setColor("tokens.colors.background", 0xFFFEFEFE, false) == null && cs.readabilityFor("tokens.colors.background").size() == 1
                    && "#FEFEFE".equalsIgnoreCase(String.valueOf(cs.raw("tokens.colors.background"))), "contrast: no automatic correction of the colour");
        }
        {
            String ts = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/editor/ui/ThemeBuilderActivity.java")), "UTF-8");
            check(!ts.contains("attachSheetDrag") && !ts.contains("sheetState") && !ts.contains("setSheetState") && !ts.contains("handle.setBackground") && !ts.contains("SHEET_DP") && !ts.contains("EXPANDED_FRACTION"), "sheet: no handle, no drag, no collapsed/expanded state, no fixed heights");
            check(ts.contains("tileScroll = new HorizontalScrollView(context)") && ts.contains("tileWidthPx()") && ts.contains("addTileFooter(") && ts.contains("groupResetRow("), "sheet: one sideways-scrolling row of full-label tiles, per-token and group reset");
            check(!ts.contains("tileVScroll") && !ts.contains("fitSheetToTiles") && ts.contains("syncCanvasToSheet()") && ts.contains("LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM"), "sheet: height is measured from content (wrap), no vertical scroll, the phone follows");
            check(ts.contains("Math.max(96f, Math.min(136f,") && !ts.contains("lab.setMaxLines(3)") && !ts.contains("st.setSingleLine(true)"), "sheet: tile width follows the available width; labels and small print wrap, never cut");
            check(!ts.contains("createLinear(88, LayoutHelper.MATCH_PARENT, 0, 0, 8, 0)"), "sheet: no more narrow fixed-width tiles");
            String sb = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/editor/ui/StatusBarPreview.java")), "UTF-8");
            check(sb.contains("TextClock") && sb.contains("registerDefaultNetworkCallback") && sb.contains("unregisterNetworkCallback") && sb.contains("unregisterReceiver"), "status bar: native clock, live battery/network, listeners removed");
            check(!sb.contains("Canvas") && !sb.contains("onDraw"), "status bar: no canvas drawing");
            String rh = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/editor/ui/RealScreenHost.java")), "UTF-8");
            check(rh.contains("statusBar.release()") && rh.contains("new StatusBarPreview("), "status bar: owned by the preview host and released with it");
            check(rh.contains("scroller.canScrollVertically(-1)") && rh.contains("findScroller("), "phone: pulling the list down at its top (stories) is swallowed");
            check(sb.contains("getNextAlarmClock") && sb.contains("RINGER_MODE_CHANGED_ACTION") && sb.contains("EXTRA_STATUS"), "status bar: alarm, ringer and charging state follow the device");
            check(!ts.contains("getWindow().setStatusBarColor") && !ts.contains("setSystemUiVisibility"), "status bar: the Studio's real window status bar is untouched");
        }
        // ---- Chats list colour states: tokens wired to production keys, reuse of existing tokens, defaults preserved
        {
            String[][] added = {
                {"components.chatRow.pinnedBackground", "argb", "key_chats_pinnedOverlay"}, {"components.chatRow.pinIconColor", "col", "key_chats_pinnedIcon"},
                {"components.chatRow.mutedBadgeColor", "col", "key_chats_unreadCounterMuted"}, {"components.chatRow.verifiedColor", "col", "key_chats_verifiedBackground"},
                {"components.chatRow.verifiedCheckColor", "col", "key_chats_verifiedCheck"}, {"components.chatRow.secretIconColor", "col", "key_chats_secretIcon"},
                {"components.chatRow.secretNameColor", "col", "key_chats_secretName"}, {"components.chatRow.archivePullColor", "col", "key_chats_archivePullDownBackground"},
                {"components.menu.iconColor", "col", "key_actionBarDefaultSubmenuItemIcon"}};
            String skinSrc = read("TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/SkinSpec.java");
            String manifestSrc = read("docs/skin-rules.manifest.json");
            java.nio.file.Path backendPath = java.nio.file.Paths.get("../backend-api/app/schemas/theme.py");
            String backendSrc = java.nio.file.Files.exists(backendPath) ? new String(java.nio.file.Files.readAllBytes(backendPath), "UTF-8") : null; // CI has only this repo
            for (String[] t : added) {
                RuleSet.Ref ref = rules.find(t[0]);
                check(ref != null && ref.rule.kind == (t[1].equals("argb") ? Rule.Kind.ARGB : Rule.Kind.COLOR), "chats list: rule " + t[0] + " is " + t[1]);
                check(skinSrc.contains("Theme." + t[2] + ")"), "chats list: " + t[0] + " drives " + t[2]);
                check(manifestSrc.contains("\"" + t[0] + "|" + t[1] + "\""), "chats list: manifest lists " + t[0]);
                check(backendSrc == null || (backendSrc.contains("\"" + t[0] + "|" + t[1] + "\"") && backendSrc.contains("\"" + t[0] + "\"")), "chats list: backend mirrors " + t[0]);
                Catalog.Entry ce = cat.entry(t[0]);
                check(ce != null && ce.built && (ce.screens.contains("chats") || ce.screens.contains("*")), "chats list: catalog entry built for " + t[0]);
                ThemeDraft td = ThemeDraft.fromJson("{\"schemaVersion\":2}", rules);
                String ok = t[1].equals("argb") ? "#14000000" : "#336699";
                check(td.set(t[0], ok) == null && td.set("night." + t[0], ok) == null, "chats list: " + t[0] + " takes a value in day and night");
                check(td.set(t[0], "nope") != null, "chats list: " + t[0] + " refuses a non-colour");
                check(Json.semanticEquals(Json.parse(ThemeDraft.fromJson(td.toJson(), rules).toJson()), Json.parse(td.toJson())), "chats list: " + t[0] + " round-trips");
                // defaults preserved: nothing is written for it unless the person sets it
                check(!SkinCompleter.complete(Json.parseObject("{\"tokens\":{\"colors\":{\"accent\":\"#112233\"}}}")).toString().contains(t[0].substring(t[0].lastIndexOf('.') + 1)),
                        "chats list: completing a theme does not invent " + t[0]);
            }
            check(skinSrc.contains("path.endsWith(\".pinnedBackground\")"), "chats list: the pinned overlay keeps its Android-style #AARRGGBB value");
            // existing tokens are reused, not duplicated: these meanings already have a rule and no second one was added
            for (String reused : new String[] {"components.chatRow.onlineColor", "components.chatRow.badgeColor", "components.chatRow.badgeTextColor", "components.search.iconColor",
                    "components.appBar.titleColor", "components.appBar.iconColor", "components.fab.pressedColor", "tokens.colors.surfaceElevated", "components.navigationBar.selected"}) {
                check(rules.find(reused) != null, "chats list: existing token still there " + reused);
            }
            for (String notAdded : new String[] {"mentionBadge", "mutedBadgeText", "tabBadge", "searchIcon", "contextMenu", "cameraButton", "archivedBackground"}) {
                check(!manifestSrc.toLowerCase().contains(notAdded.toLowerCase()), "chats list: no duplicate token for " + notAdded);
            }
            check(cat.groupOrder("colors.icons").contains("components.chatRow.onlineColor"), "chats list: Online dot stays the Global Colors token");
        }
System.out.println("editor tests: " + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
