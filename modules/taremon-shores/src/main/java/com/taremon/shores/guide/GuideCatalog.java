package com.taremon.shores.guide;

import com.google.gson.*;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.anchorlib.identity.Morph;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Read-only reference data derived from the same registries and resource feeding plans as play. */
public final class GuideCatalog {
  public record Entry(String key, Morph morph, int sprite, int variants, boolean young) {
    public String title() {
      return morph.displayName() + (young ? " · young" : "");
    }
  }

  private static final Map<String, Morph> MORPHS = new LinkedHashMap<>();
  public static final Map<String, Entry> ENTRIES;
  private static final JsonObject BIOLOGY = loadBiology();
  public static final Map<String, String> TERMS = new LinkedHashMap<>();

  static {
    for (var m : ShoreMorph.values()) add(m);
    for (var m : FaunaMorph.values()) add(m);
    for (var m : CnidarianMorph.values()) add(m);
    for (var m : AlgalMorph.values()) add(m);
    for (var m : PlanktonMorph.values()) add(m);
    add(ShoreGuilds.GULL_MORPH);
    add(ShoreGuilds.BORING_SPONGE);
    add(ShoreGuilds.CORAL_MORPH);
    add(com.taremon.shores.reef.ReefSymbiontMorph.REEF_SYMBIONT);
    var entries = new LinkedHashMap<String, Entry>();
    try (var in =
        GuideCatalog.class.getResourceAsStream("/assets/taremon_shores/guide/sprites.json")) {
      if (in == null) throw new IllegalStateException("Missing guide manifest");
      for (var item :
          JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
              .getAsJsonArray()) {
        var o = item.getAsJsonObject();
        String k = o.get("key").getAsString();
        var m = MORPHS.get(base(k));
        if (m == null) throw new IllegalStateException("Unregistered guide morph " + k);
        entries.put(
            k,
            new Entry(
                k,
                m,
                o.get("index").getAsInt(),
                o.get("phenotypes").getAsInt(),
                k.endsWith("/young")));
      }
    } catch (IOException e) {
      throw new ExceptionInInitializerError(e);
    }
    ENTRIES = Collections.unmodifiableMap(entries);
    term(
        "suitability",
        "Suitability estimates whether local conditions suit an organism. The cell overlay uses"
            + " adult baseline genes; ? means required data or a full biological profile is"
            + " missing, not a zero or a complete percentage. Individual [[perception|perception]]"
            + " and routes are separate. [[niche|Reference ranges]], [[genetics|genes]], stage,"
            + " food and available space matter. A high score does not promise a reachable route.");
    term(
        "niche",
        "The displayed ranges are broad game reference envelopes, not measured lethal limits. The"
            + " central band is preferred; tolerance declines towards the endpoints. Individual"
            + " [[genetics|genes]] can modify responses.");
    term(
        "temperature",
        "Temperature is shown in °C using the ocean solver's conversion. Currents, weather and"
            + " local sources can change it. Compare it with the organism's [[niche|reference"
            + " envelope]].");
    term(
        "salinity",
        "Salinity uses the ocean solver's practical salinity scale. Freshwater and marine organisms"
            + " have different envelopes. Salt sources and transport affect local water.");
    term(
        "oxygen",
        "Oxygen is a normalized ecological resource from 0 to 1, not mg/L. Respiration consumes it"
            + " and illuminated [[photosynthesis|producers]] can replenish it. Shortage causes"
            + " [[hypoxia|hypoxia]].");
    term(
        "hypoxia",
        "Low [[oxygen|oxygen]] can prevent normal activity and damage organisms. Food alone cannot"
            + " compensate for a respiratory shortage.");
    term(
        "depth",
        "Depth is the actual water column in metres. It is not a fraction of the Anchor volume."
            + " [[light|Light]] and reference depth envelopes are distinct influences.");
    term(
        "light",
        "Available light supports [[photosynthesis|photosynthesis]]. Water depth and local"
            + " conditions reduce it. Visual fog is not a measurement of ecological light.");
    term(
        "photosynthesis",
        "Illuminated producers use local light and minerals to maintain and grow biomass."
            + " Respiration continues in darkness; this is not unlimited free growth.");
    term(
        "genetics",
        "The organisms of [[taremon|Taremon]], an Earth-like world, carry 17 inherited trait loci"
            + " in this game. This compact genome is Taremon biology, not a claim that Earth"
            + " animals have only 17 genes. Genetic traits affect tolerance, physiology and"
            + " inherited appearance. Discovery records which phenotypes you have actually observed"
            + " in this world; it never generates a new organism.");
    term(
        "foodweb",
        "Food links indicate possible resources or prey, not guaranteed meals. Stage, size, hunger,"
            + " access, handling and encounters determine what is eaten.");
    term(
        "detritus",
        "Detritus is the local pool of dead organic material. Different feeders have different"
            + " preferences and handling costs.");
    term(
        "minerals",
        "Minerals are abiotic resources used by producers and biological construction. Their"
            + " availability is distinct from [[salinity|salinity]].");
    term(
        "carrion",
        "A carcass is a finite food resource. A scavenger must detect, reach and handle it before"
            + " it can feed.");
    term(
        "guild",
        "A guild groups ecological functions. Morphs can share a guild while having different"
            + " inherited capabilities and [[niche|preferences]].");
    term(
        "lifecycle",
        "Young organisms can have different models, food and movement from adults. A nursery is not"
            + " necessarily suitable adult habitat.");
    term(
        "collective",
        "A collective represents many tiny organisms as a local biomass pool rather than a separate"
            + " entity for each organism.");
    term(
        "colonial",
        "A colony has its own biological state and can contain many connected units. Colonial and"
            + " [[collective|collective]] are independent properties.");
    term(
        "sessile",
        "Sessile organisms remain attached to a support. Their dispersing young may be mobile."
            + " Semisessile organisms can relocate under suitable conditions.");
    term(
        "memory",
        "Individual behavioural memory is bounded. Past encounters can affect future decisions"
            + " without scanning the whole world or using generative AI.");
    term(
        "nursing",
        "A young whale can receive milk from its mother. The transfer uses actual maternal"
            + " reserves; later feeding depends on development and access.");
    term(
        "parental_feeding",
        "A dependent gull chick receives food from an adult. Later stages can acquire other food as"
            + " their capabilities develop.");
    term(
        "morph",
        "A morph is an inherited body and behaviour variant within an in-game [[guild|guild]]. A"
            + " [[phenotype|phenotype]] is an appearance variant of that morph, not a separate"
            + " guild.");
    term(
        "phenotype",
        "Phenotypes are inherited appearance variants. The guide uses one base sprite per"
            + " [[morph|morph]]. Only variants actually observed are revealed in"
            + " [[discovery|discoveries]].");
    term(
        "discovery",
        "Observations are recorded for your player in this world. Reading a page does not unlock a"
            + " [[phenotype|phenotype]] or spawn an organism.");
    term(
        "perception",
        "An organism searches a bounded local neighbourhood for food, threats and useful places."
            + " Detection does not guarantee a usable [[navigation|route]], and remembered"
            + " information can become outdated.");
    term(
        "navigation",
        "Navigation must find space for the physical body, not just a point. Water continuity,"
            + " obstacles and body clearance can prevent a route even in a"
            + " high-[[suitability|suitability]] cell. A creature must reach a resource before"
            + " handling it.");
    term(
        "utility",
        "Utility AI compares competing needs and opportunities. An attractive goal is a preference,"
            + " not proof that it can be completed. [[memory|Memory]], local"
            + " [[perception|perception]] and action persistence influence decisions.");
    term(
        "energy",
        "Energy reserves are finite. Feeding and [[photosynthesis|photosynthesis]] can replenish"
            + " them; maintenance and activity spend them. A good [[niche|habitat envelope]] alone"
            + " cannot prevent starvation.");
    term(
        "reproduction",
        "Reproduction depends on the implemented life cycle, development, compatible partners and"
            + " available reserves. [[lifecycle|Young stages]] can disperse or feed differently"
            + " from adults.");
    term(
        "currents",
        "Water transport changes local [[temperature|temperature]], [[salinity|salinity]] and"
            + " available resources. Drifting is different from active swimming: a resting organism"
            + " can still move with the current.");
    term(
        "filter_feed",
        "Filter feeding captures suspended food through implemented feeding plans. It requires"
            + " suitable local resources and access; an open mouth alone is not evidence of food"
            + " transfer. See the [[foodweb|food web]].");
    term(
        "burrow",
        "Burrowing uses suitable substrate as cover. Digging and a maintained nursery are separate"
            + " capabilities; possessing this tag does not imply every species builds a nest.");
    term(
        "swim",
        "Swimming is active movement through water. Sustained swimming, diving and passive"
            + " [[currents|drift]] are separate capabilities. Physical [[navigation|clearance]]"
            + " still matters.");
    term(
        "walk",
        "Walking and crawling depend on usable surfaces. Being able to walk does not imply good"
            + " survival on land: [[oxygen|respiration]], moisture and [[niche|environmental"
            + " preferences]] remain relevant.");
    term(
        "shell_bearing",
        "A shell-bearing organism uses a shell for protection or support. A carried shell and a"
            + " growing attached shell have different ownership and growth rules. Shell size can"
            + " also affect [[navigation|clearance]].");
    term(
        "anchored",
        "An anchored organism participates in an Anchor simulation. This does not mean it is"
            + " physically attached to the ground: [[sessile|sessility]] is a separate property.");
    term(
        "capabilities",
        "Capabilities describe implemented actions or body affordances. They are shared across"
            + " [[guild|guilds]] when biologically appropriate; [[morph|morphs]] can add"
            + " specialised actions. Tags are not evidence that an action is happening now.");
    term(
        "fly",
        "Flight is active aerial locomotion. Landing, walking and floating are different ways of"
            + " reaching local resources. A flying adult does not imply that a dependent"
            + " [[lifecycle|chick]] can fly.");
    term(
        "grasp",
        "Grasping is an implemented ability to manipulate a target, not a promise that every object"
            + " can be carried. A successful interaction must preserve ownership of food, a shell"
            + " or a passenger.");
    term(
        "parasitic",
        "A parasitic interaction obtains resources from a living host. It is distinct from"
            + " [[carrion|scavenging]] dead tissue and from harmless attachment.");
    term(
        "paternal_incubation",
        "Paternal incubation associates developing offspring with the father. Development and birth"
            + " use the implemented [[reproduction|reproductive cycle]], not a generic maternal"
            + " rule.");
    term(
        "sustained_swim",
        "Sustained swimming provides persistent propulsion through water. It differs from brief"
            + " swimming pulses and passive [[currents|drift]]. Fatigue, local conditions and"
            + " [[navigation|obstacles]] can still constrain movement.");
    term(
        "dive",
        "Diving is underwater locomotion. It does not establish a universal maximum depth or remove"
            + " [[oxygen|respiratory]] and [[niche|environmental]] needs.");
    term(
        "float",
        "Floating or drifting can move an organism with [[currents|currents]] without directed"
            + " propulsion. Floating is not evidence that the animal has chosen a distant target.");
    term(
        "tail_anchor",
        "Tail anchoring uses a gripping tail to hold position on a suitable support. This is"
            + " distinct from being [[anchored|managed by an Anchor]] or being permanently"
            + " [[sessile|sessile]].");
    term(
        "modular_growth",
        "Modular growth builds an organism from repeated biological units. A [[colonial|colony]]"
            + " can contain multiple units while retaining its own state; this is different from a"
            + " [[collective|collective biomass pool]].");
    term(
        "marine",
        "Marine organisms live primarily in seawater. Their actual [[salinity|salinity]] tolerance"
            + " varies by morph; marine is a description, not a universal hard limit.");
    term(
        "freshwater",
        "Freshwater organisms favour low-salinity water. Check their own [[niche|reference"
            + " envelope]] instead of using the preference of a marine relative.");
    term(
        "aerial",
        "Aerial locomotion uses flight through air. It does not imply that an organism never walks,"
            + " lands or floats.");
    term(
        "terrestrial",
        "Terrestrial locomotion uses land surfaces. Walking capability alone does not guarantee"
            + " survival away from water.");
    term(
        "semi_sessile",
        "A semisessile organism spends much of its time attached or in one position but can"
            + " relocate under appropriate conditions. This differs from a permanently"
            + " [[sessile|sessile]] adult.");
    term(
        "hunger",
        "Hunger expresses an unmet food need: a higher value means more urgent feeding. It is"
            + " different from the quantity of food nearby.");
    term(
        "energy",
        "Available energy supports activity. Rest and feeding affect reserves; a higher reserve is"
            + " not the same as stronger hunger.");
    term(
        "happiness",
        "Wellbeing responds to biological state and events. It influences decisions but is not"
            + " proof of a successful feeding or reproductive action.");
    term(
        "fear",
        "Threat reflects perceived local danger. Escaping is an attempt to become safer, not proof"
            + " that safety has already been reached.");
    term(
        "thirst",
        "Thirst is a need for usable drinking water when a creature has that physiology. It differs"
            + " from the moisture of its surroundings.");
    term(
        "circadian_phase",
        "The current phase of the simulated daily cycle. Inherited timing preferences can bias"
            + " activity without forcing every animal to act identically.");
    term(
        "circadian_affinity",
        "An inherited preference for phases of the daily cycle. It biases choices rather than"
            + " overriding urgent survival needs.");
    term(
        "experience",
        "Past outcomes can influence later choices through bounded individual [[memory|memory]]. It"
            + " does not reveal unobserved food or threats.");
    term(
        "phytoplankton",
        "A [[collective|collective]] of photosynthetic microscopic producers that supplies food to"
            + " filter feeders and other consumers.");
    term(
        "zooplankton",
        "An aggregated consumer-plankton pool. The individual copepod, krill, seed-shrimp and"
            + " sea-butterfly entities are separate physical organisms.");
    term(
        "macroalgae",
        "The shared grazing resource produced by algal patches. Its food icon is Ulva, while the"
            + " seven algal morphs retain separate habitat preferences and share finite"
            + " quarter-block surface plots.");
    term(
        "metamorphosis",
        "Development changes the body while retaining the same individual and spending actual"
            + " reserves. It is not replacement by an unrelated adult.");
    term(
        "drilling",
        "Murex aligns against a physical shell and perforates actual material before reaching"
            + " tissue. Burial and inaccessible routes can prevent contact.");
    term(
        "bioluminescence",
        "Visible light-emitting details can remain noticeable in darkness without increasing"
            + " ecological daylight or providing photosynthetic food.");
    term(
        "local_sun",
        "The Local Sun is the light of an Anchor\'s local sky. Its cycle follows"
            + " [[simulation_time|local time]], shaping daylight and the environment. Taremon"
            + " folklore calls it the World\'s Lantern: coastal naturalists tell children that it"
            + " lights the shore so every returning gull can find its nest. This tale is told in"
            + " the coastal settlements of [[taremon|Taremon]].");
    term(
        "tidal_moon",
        "Tidal Moon presides over Taremon\'s ocean sky, accompanied by [[moonlets|two little"
            + " satellites]]. Sailors call it the Keeper of the Tides and imagine its pale face"
            + " listening to the whales below. That is coastal folklore; actual water conditions"
            + " follow the Anchor\'s environmental simulation and [[simulation_time|clock]].");
    term(
        "moonlets",
        "The two small companions of [[tidal_moon|Tidal Moon]] are nicknamed Pearl and Cinder in"
            + " Taremon shore stories. Together they are the Wandering Twins: Pearl is said to"
            + " collect the whispers of the deep, while Cinder carries them up to the"
            + " [[local_sun|World\'s Lantern]]. Those are the names given to them in the oldest"
            + " shore tales.");
    term(
        "taremon",
        "Taremon is an Earth-like world with its own living organisms. Their 17-locus inherited"
            + " trait system and some life cycles, abilities and guild groupings belong to Taremon."
            + " Earth biology inspires them, but is not an exact description of every creature"
            + " here. Look up the [[local_sun|Local Sun]], [[tidal_moon|Tidal Moon]] and its"
            + " [[moonlets|two little satellites]] for stories of this world. Habitat, food, growth"
            + " and reproduction still have ecological consequences.");
    term(
        "simulation_time",
        "Dates, ages and durations follow the linked Anchor\'s simulation clock and local day"
            + " length. A paused Anchor does not advance biological age; changing its speed changes"
            + " simulated time, not real-world minutes. A day here means a local day of Taremon."
            + " Dates describe an event; age describes time lived and starts at zero. The"
            + " [[local_sun|Local Sun]] and [[tidal_moon|Tidal Moon]] belong to this local sky.");
    term(
        "gene_0",
        "Primary value chooses which broad need receives an inherited emphasis: resources, energy,"
            + " wellbeing, safety, environment or reproduction. These are categories, not"
            + " low-to-high strength values. An inactive locus has no current expression in that"
            + " morph; inherited values are not guarantees of an action.");
    term(
        "gene_1",
        "Deprivation tolerance selects which kind of shortage or stress the animal is comparatively"
            + " prepared to endure. A category changes the tolerated need, not every tolerance at"
            + " once. An inactive locus has no current expression in that morph; inherited values"
            + " are not guarantees of an action.");
    term(
        "gene_2",
        "Crisis priority chooses a favoured emergency strategy, such as finding food, resting,"
            + " seeking safety or continuing an existing action. It does not guarantee that"
            + " strategy is available. An inactive locus has no current expression in that morph;"
            + " inherited values are not guarantees of an action.");
    term(
        "gene_3",
        "Higher drive intensity strengthens motivational weighting. The numeric range maps from 0.8"
            + " to 1.2 times the baseline drive; it does not increase physical speed. An inactive"
            + " locus has no current expression in that morph; inherited values are not guarantees"
            + " of an action.");
    term(
        "gene_4",
        "Higher action-cost sensitivity gives energetic and other action costs more weight. Low"
            + " values make costly alternatives less discouraging; high values favour economy. An"
            + " inactive locus has no current expression in that morph; inherited values are not"
            + " guarantees of an action.");
    term(
        "gene_5",
        "Higher action threshold requires a stronger opportunity before starting. Its derived start"
            + " threshold ranges from 0.12 to 0.40; it is not extra health or a success"
            + " probability. An inactive locus has no current expression in that morph; inherited"
            + " values are not guarantees of an action.");
    term(
        "gene_6",
        "Higher persistence increases minimum commitment, raises the margin required to switch and"
            + " lowers the abandonment threshold. It reduces indecisive switching without granting"
            + " an unreachable route. An inactive locus has no current expression in that morph;"
            + " inherited values are not guarantees of an action.");
    term(
        "gene_7",
        "Higher risk tolerance makes perceived danger less discouraging in applicable choices. It"
            + " does not make an animal immune to injury. An inactive locus has no current"
            + " expression in that morph; inherited values are not guarantees of an action.");
    term(
        "gene_8",
        "Higher metabolic efficiency improves the inherited maintenance-efficiency factor where"
            + " physiology uses it. It does not create food or override species-specific needs. An"
            + " inactive locus has no current expression in that morph; inherited values are not"
            + " guarantees of an action.");
    term(
        "gene_9",
        "Higher deprivation resilience improves the inherited resilience factor under shortage. It"
            + " does not remove starvation or hypoxia. An inactive locus has no current expression"
            + " in that morph; inherited values are not guarantees of an action.");
    term(
        "gene_10",
        "Higher recovery efficiency strengthens the inherited recovery factor in applicable"
            + " recovery processes. Recovery still requires the relevant conditions and resources."
            + " An inactive locus has no current expression in that morph; inherited values are not"
            + " guarantees of an action.");
    term(
        "gene_11",
        "Higher oxygen tolerance improves the inherited oxygen-tolerance factor, from 0.85 to 1.15."
            + " It does not allow a water breather to breathe air automatically. An inactive locus"
            + " has no current expression in that morph; inherited values are not guarantees of an"
            + " action.");
    term(
        "gene_12",
        "Higher habitat plasticity broadens inherited environmental flexibility where the habitat"
            + " model expresses it. It does not remove the morph's environmental niche. An inactive"
            + " locus has no current expression in that morph; inherited values are not guarantees"
            + " of an action.");
    term(
        "gene_13",
        "Higher fertility strengthens the inherited reproductive factor. Reproduction still needs"
            + " compatible partners, development and reserves. An inactive locus has no current"
            + " expression in that morph; inherited values are not guarantees of an action.");
    term(
        "gene_14",
        "Higher maturation rate increases developmental progress per unit of simulation time when"
            + " nutrition and comfort permit. It does not produce instant adults without growth"
            + " resources. An inactive locus has no current expression in that morph; inherited"
            + " values are not guarantees of an action.");
    term(
        "gene_15",
        "Higher longevity increases the inherited lifespan factor. Death from injury, starvation or"
            + " oxygen shortage can still occur earlier. An inactive locus has no current"
            + " expression in that morph; inherited values are not guarantees of an action.");
    term(
        "gene_16",
        "Phenotypic variant selects inherited appearance A\u2013Z. It is a category rather than a"
            + " strength scale; special variant sprites appear in Discoveries after observation. An"
            + " inactive locus has no current expression in that morph; inherited values are not"
            + " guarantees of an action.");
    for (var e : ENTRIES.values()) {
      String g = guildLabel(e.morph);
      TERMS.putIfAbsent(
          "term:guild_" + g.toLowerCase(Locale.ROOT).replace(' ', '_'),
          "The "
              + g
              + " guild is an in-game grouping shared by its member [[morph|morphs]]. "
              + guildContext(g)
              + "It is not a complete zoological taxonomy. Members can have different"
              + " [[capabilities|capabilities]], [[niche|habitat preferences]] and [[lifecycle|life"
              + " cycles]]. Open their pages to compare [[foodweb|food relationships]] and observed"
              + " [[phenotype|phenotypes]].");
    }
  }

  /** Display names do not rename persisted guild identifiers. */
  public static String guildLabel(Morph morph) {
    return switch (base(morph.guild().id())) {
      case "hermit_crab" -> "Crab";
      case "chonky_shrimp" -> "Shrimp";
      case "blue_whale" -> "Whale";
      case "stingray" -> "Ray";
      case "forager_fish" -> "Fish";
      default -> title(base(morph.guild().id()));
    };
  }

  private static String guildContext(String guild) {
    return switch (guild) {
      case "Crab" ->
          "Hermit crabs carry a borrowed shell, whereas shore crabs use their own body covering."
              + " Their shared grouping does not make their shell mechanics identical. ";
      case "Shrimp" ->
          "Chonky shrimp, mantis shrimp, prawn and crayfish share this grouping. Their"
              + " morph-specific locomotion, habitat and resource plans remain distinct. Digging is"
              + " a mantis capability, not a universal shrimp action. ";
      case "Bivalve" ->
          "This game's shell-growth grouping includes clam, mussel, oyster, urchin and razor"
              + " limpet. This is a simulation grouping: a real sea urchin is an echinoderm, not a"
              + " bivalve mollusc. Compare the individual pages rather than treating the guild name"
              + " as scientific classification. ";
      case "Syngnathid" ->
          "Seahorses are fish, not crabs. Their implemented capabilities include swimming, tail"
              + " anchoring and paternal incubation. ";
      case "Macroalgae" ->
          "Ulva, Fucus and Palmaria are distinct producer morphs. Compare their habitat reference"
              + " envelopes and local light and mineral resources; their colours are not measures"
              + " of health. ";
      case "Whale" ->
          "The blue whale uses filter-feeding capabilities. Dependent young can receive maternal"
              + " milk before later feeding stages; nearby prey is not proof of ingestion. ";
      case "Hagfish" ->
          "The normal and deep morphs share this grouping. Carrion must be detected and reached"
              + " before scavenging can transfer resources. ";
      case "Cnidarian" ->
          "Anemone, jellyfish and barnacle colony share this in-game grouping. A real barnacle is a"
              + " crustacean, not a cnidarian. Their implemented mobile and attached stages differ."
              + " ";
      default -> "";
    };
  }

  private static String guildLink(Morph morph) {
    String label = guildLabel(morph);
    return "[[guild_" + label.toLowerCase(Locale.ROOT).replace(' ', '_') + "|" + label + "]]";
  }

  private static String linked(String text) {
    var matcher =
        java.util.regex.Pattern.compile(
                "(?i)\\b(detritus|phytoplankton|zooplankton|macroalgae|salinity|oxygen|temperature|metamorphosis|drilling|marine|freshwater|aerial|terrestrial|colonial|collective|bioluminescence)\\b")
            .matcher(text);
    var out = new StringBuffer();
    while (matcher.find())
      matcher.appendReplacement(
          out,
          java.util.regex.Matcher.quoteReplacement(
              "[[" + matcher.group().toLowerCase(Locale.ROOT) + "|" + matcher.group() + "]]"));
    matcher.appendTail(out);
    return out.toString();
  }

  private static String lifeMode(Entry e) {
    String k = base(e.key);
    String environment =
        k.equals("gull")
            ? "Air-breathing coastal bird: [[aerial|aerial]], [[terrestrial|terrestrial]] and"
                + " surface-water movement."
            : k.equals("crayfish")
                ? "[[freshwater|Freshwater]] bottom-dweller."
                : "Aquatic [[marine|marine]] organism; consult its own [[salinity|salinity]]"
                    + " envelope.";
    if (e.young
        && (e.morph instanceof CnidarianMorph
            || k.equals("barnacle_colony")
            || k.equals("reef_echinoderm")
            || k.equals("boring_sponge")))
      return environment
          + " Mobile dispersing young; the adult's attached or [[semi_sessile|semisessile]] form is"
          + " a later stage.";
    var c = new com.taremon.anchorlib.biology.organism.CreatureCapabilities(e.morph.capabilities());
    var modes = new ArrayList<String>();
    if (c.has(com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.COLLECTIVE))
      modes.add("[[collective|collective population]]");
    if (c.has(com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.COLONIAL))
      modes.add("[[colonial|colonial growth]]");
    if (c.has(com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.SEMI_SESSILE))
      modes.add("[[semi_sessile|semisessile]]");
    else if (c.has(com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.SESSILE))
      modes.add("[[sessile|sessile]]");
    else modes.add("mobile");
    return environment
        + " Life form: "
        + String.join(", ", modes)
        + ". See the linked movement traits for how it travels or attaches.";
  }

  private static JsonObject loadBiology() {
    try (var in =
        GuideCatalog.class.getResourceAsStream("/assets/taremon_shores/guide/biology.json")) {
      if (in == null) throw new IllegalStateException("Missing biology reference");
      return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
          .getAsJsonObject();
    } catch (IOException e) {
      throw new ExceptionInInitializerError(e);
    }
  }

  private static void add(Morph m) {
    MORPHS.put(base(m.id()), m);
  }

  private static void term(String key, String text) {
    TERMS.put("term:" + key, text);
  }

  public static String base(String key) {
    return key.replace("taremon_shores:", "").replace("/young", "");
  }

  public static Entry entry(String key) {
    return ENTRIES.get(key);
  }

  public static String key(Object subject) {
    if (!(subject instanceof Creature c)) return "";
    String k = base(c.morph().id());
    boolean young =
        subject instanceof BiologicalOrganism b
                && b.lifeHistoryState().stage().name().equals("BABY")
            || subject instanceof SessileOrganism s && s.maturity < .25
            || subject instanceof PorousBody p && p.cycle.mode.name().equals("PROPAGULE");
    return young && ENTRIES.containsKey(k + "/young")
        ? k + "/young"
        : ENTRIES.containsKey(k) ? k : "";
  }

  public static int phenotype(Object subject) {
    String key = key(subject);
    var e = entry(key);
    if (e == null) return 0;
    String p =
        subject instanceof BiologicalOrganism b
            ? b.geneticState().genome().phenotype()
            : subject instanceof SessileOrganism s ? s.genetics.genome().phenotype() : "A";
    return Math.floorMod(p.charAt(0) - 'A', e.variants);
  }

  public static JsonObject reference(String key) {
    var e = entry(key);
    var o = new JsonObject();
    o.addProperty("key", key);
    o.addProperty("title", e == null ? title(key) : e.title());
    if (e != null) o.addProperty("sprite", e.sprite);
    return o;
  }

  public static String title(String key) {
    if (key.startsWith("term:gene_"))
      try {
        int n = Integer.parseInt(key.substring("term:gene_".length()));
        return com.taremon.anchorlib.biology.inspection.MindProvider.human(
            com.taremon.anchorlib.biology.genetics.Genome17.Locus.values()[n].name());
      } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
      }

    String t = key.replace("term:", "").replace('_', ' ');
    return t.isEmpty() ? "Field guide" : Character.toUpperCase(t.charAt(0)) + t.substring(1);
  }

  public static JsonArray index() {
    var a = new JsonArray();
    for (var e : ENTRIES.values())
      if (!e.young) {
        var o = reference(e.key);
        o.addProperty("group", guildLabel(e.morph));
        o.addProperty("hasYoung", ENTRIES.containsKey(e.key + "/young"));
        a.add(o);
      }
    for (var key : TERMS.keySet()) {
      var o = reference(key);
      o.addProperty("group", "Ecology");
      a.add(o);
    }
    return a;
  }

  public static JsonObject article(String key, Set<String> known) {
    var out = reference(key);
    var paragraphs = new JsonArray();
    out.add("paragraphs", paragraphs);
    if (TERMS.containsKey(key)) {
      paragraphs.add(TERMS.get(key));
      if (key.startsWith("term:guild_")) {
        var members = new LinkedHashSet<String>();
        for (var member : ENTRIES.values())
          if (!member.young
              && key.equals(
                  "term:guild_"
                      + guildLabel(member.morph).toLowerCase(Locale.ROOT).replace(' ', '_')))
            members.add(member.key);
        var groups = new JsonArray();
        group(groups, "Guild relatives", members);
        out.add("groups", groups);
      }
      return out;
    }
    var e = entry(key);
    if (e == null) {
      paragraphs.add("Choose an organism or ecological concept from the index.");
      return out;
    }
    var bio = BIOLOGY.getAsJsonObject(base(key));
    paragraphs.add(e.morph.displayName() + " · " + guildLink(e.morph) + " [[guild|guild]].");
    paragraphs.add(linked(bio.get(e.young ? "young" : "adult").getAsString()));
    if (e.young) paragraphs.add("Adult life: " + linked(bio.get("adult").getAsString()));
    paragraphs.add("Field note: " + linked(bio.get("fact").getAsString()));
    out.addProperty("habitatNotes", linked(bio.get("habitat").getAsString()));
    out.addProperty("foodNotes", linked(bio.get("feeding").getAsString()));
    if (e.young && base(key).equals("blue_whale"))
      out.addProperty(
          "foodNotes",
          "A dependent calf receives real milk from its own mother; adult filter feeding describes"
              + " its later repertoire.");
    if (e.young && base(key).equals("gull"))
      out.addProperty(
          "foodNotes", "An associated parent transfers actual stored food to its dependent chick.");
    if (e.young && e.morph instanceof ShoreMorph sm) {
      String diet =
          sm.bivalve()
              ? "Phytoplankton and detritus"
              : sm.shrimp()
                  ? "Zooplankton and detritus"
                  : sm.guild() == ShoreGuilds.GASTROPOD
                      ? "Detritus"
                      : "Detritus, macroalgae and a small phytoplankton contribution";
      out.addProperty(
          "foodNotes",
          diet
              + " form this young stage's local diet; adult specialisations appear on the adult"
              + " page.");
    }
    var capabilities =
        new com.taremon.anchorlib.biology.organism.CreatureCapabilities(e.morph.capabilities());
    var tags = new ArrayList<String>();
    for (var label : capabilities.labels()) {
      String tag = label.toLowerCase(Locale.ROOT);
      String target =
          switch (tag) {
            case "sustained_swim", "dive", "float" -> tag;
            case "crawl", "climb" -> "walk";
            case "semi_sessile" -> "semi_sessile";
            case "dig" -> "burrow";
            case "photosynthetic" -> "photosynthesis";
            default -> TERMS.containsKey("term:" + tag) ? tag : "capabilities";
          };
      tags.add("[[" + target + "|" + tag.replace('_', ' ') + "]]");
    }
    if (!tags.isEmpty())
      paragraphs.add(
          "Movement and [[capabilities|traits]]: "
              + String.join(", ", tags)
              + ". Activity depends on life stage and current"
              + " conditions.");
    paragraphs.add(lifeMode(e));
    var ranges = new JsonArray();
    out.add("ranges", ranges);
    EnvironmentalNiche.Profile profile = null;
    if (e.morph instanceof AlgalMorph algae) profile = algae.niche;
    else if (base(key).equals("branching_coral_prototype"))
      profile = SettlementHabitat.coralNiche();
    else if (e.morph instanceof ShoreMorph
        || e.morph instanceof FaunaMorph
        || e.morph instanceof CnidarianMorph
        || base(key).equals("boring_sponge")
        || base(key).equals("gull"))
      profile = EnvironmentalNiche.of(base(key).toUpperCase(Locale.ROOT));
    if (profile != null) {
      range(ranges, "temperature", "Temperature", "°C", profile.temperatureC());
      if (!base(key).equals("gull")) {
        range(ranges, "salinity", "Salinity", "PSU", profile.salinity());
        range(ranges, "depth", "Depth", "m", profile.depthMetres());
      }
    } else
      paragraphs.add(
          "This representation uses resource and lifecycle conditions rather than a separately"
              + " defined three-axis reference envelope.");
    var groups = new JsonArray();
    out.add("groups", groups);
    group(groups, "Eats / uses", foods(e));
    var predators = new LinkedHashSet<String>();
    for (var other : ENTRIES.values())
      if (!other.young && foods(other).contains(e.morph instanceof AlgalMorph ? "ulva" : base(key)))
        predators.add(other.key);
    group(groups, "Potential predators", predators);
    var stages = new LinkedHashSet<String>();
    stages.add(base(key));
    if (ENTRIES.containsKey(base(key) + "/young")) stages.add(base(key) + "/young");
    group(groups, "Life stages", stages);
    var relatives = new LinkedHashSet<String>();
    for (var other : ENTRIES.values())
      if (!other.young
          && other.morph.guild().equals(e.morph.guild())
          && !other.key.equals(base(key))) relatives.add(other.key);
    group(groups, "Guild relatives", relatives);
    var variants = new JsonArray();
    out.add("phenotypes", variants);
    int phenotypeStart = 0;
    for (var previous : ENTRIES.values()) {
      if (!previous.young && previous.key.equals(base(key))) break;
      if (!previous.young) phenotypeStart += previous.variants;
    }
    int observed = 0;
    for (int i = 0; i < e.variants; i++) {
      var v = reference(base(key));
      boolean seen = known.contains(base(key) + "#" + i);
      v.addProperty("known", seen);
      v.addProperty("phenotypeSprite", phenotypeStart + i);
      v.addProperty(
          "label",
          seen
              ? (base(key).equals("barnacle_colony")
                  ? com.taremon.shores.ecology.BarnacleAppearance.description(i)
                  : "Phenotype " + (char) ('A' + i))
              : "???");
      variants.add(v);
      if (seen) observed++;
    }
    out.addProperty("observed", observed);
    return out;
  }

  private static void range(
      JsonArray a, String key, String title, String unit, EnvironmentalNiche.Range r) {
    var o = new JsonObject();
    o.addProperty("key", "term:" + key);
    o.addProperty("title", title);
    o.addProperty("unit", unit);
    o.addProperty("minimum", r.minimum());
    o.addProperty("low", r.preferredLow());
    o.addProperty("high", r.preferredHigh());
    o.addProperty("maximum", r.maximum());
    a.add(o);
  }

  private static void group(JsonArray groups, String title, Collection<String> keys) {
    if (keys.isEmpty()) return;
    var o = new JsonObject();
    o.addProperty("title", title);
    var a = new JsonArray();
    for (var key : keys)
      if (ENTRIES.containsKey(key) || TERMS.containsKey(key)) {
        var ref = reference(key);
        if (title.equals("Eats / uses") && key.equals("ulva"))
          ref.addProperty("title", "Macroalgae · Ulva icon");
        a.add(ref);
      }
    o.add("items", a);
    groups.add(o);
  }

  public static Set<String> foods(Entry e) {
    var out = new LinkedHashSet<String>();
    for (var f : LocalFeeding.Food.values()) {
      var plan =
          e.morph instanceof ShoreMorph s
              ? LocalFeeding.plan(s, e.young, f)
              : e.morph instanceof FaunaMorph m ? LocalFeeding.plan(m, f) : null;
      if (plan == null) continue;
      switch (f) {
        case MACROALGAE -> out.add("ulva");
        case PHYTOPLANKTON -> out.add("phytoplankton");
        case ZOOPLANKTON -> out.add("zooplankton");
        case DETRITUS -> out.add("term:detritus");
      }
    }
    String k = base(e.key);
    if (e.morph instanceof AlgalMorph || List.of("phytoplankton", "reef_symbiont").contains(k))
      out.addAll(List.of("term:light", "term:minerals"));
    if (k.equals("zooplankton")) out.addAll(List.of("phytoplankton", "term:detritus"));
    if (k.equals("boring_sponge")) out.add("term:detritus");
    if (k.equals("branching_coral_prototype")) out.addAll(List.of("zooplankton", "term:light"));
    if (k.equals("reef_echinoderm") || e.morph instanceof CnidarianMorph && !e.young)
      out.add("zooplankton");
    if (e.young && k.equals("gull")) out.add("term:parental_feeding");
    if (e.young && k.equals("blue_whale")) out.add("term:nursing");
    if (!e.young) {
      if (List.of("murex", "sea_star", "stingray", "gull").contains(k))
        out.addAll(List.of("clam", "mussel", "oyster", "urchin", "razor_limpet"));
      if (List.of("sea_star", "stingray", "chonky_shrimp", "mantis_shrimp", "crayfish", "gull")
          .contains(k)) out.addAll(List.of("turban_snail", "murex", "hermit_crab"));
      if (k.equals("sea_star")) out.addAll(List.of("boring_sponge", "anemone"));
      if (k.equals("stingray") || k.equals("gull"))
        out.addAll(List.of("chonky_shrimp", "mantis_shrimp", "prawn", "crayfish"));
      if (List.of("hagfish", "deep_hagfish", "gull").contains(k)) out.add("term:carrion");
      if (k.equals("seahorse") || k.equals("blue_whale"))
        out.addAll(
            List.of("zooid_copepod", "zooid_ostracod", "zooid_krill", "zooid_sea_butterfly"));
      if (k.equals("blue_whale")) out.add("jellyfish");
    }
    return out;
  }

  private GuideCatalog() {}
}
