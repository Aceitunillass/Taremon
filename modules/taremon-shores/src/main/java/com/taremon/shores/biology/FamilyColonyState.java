package com.taremon.shores.biology;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.world.phys.Vec3;
import com.google.gson.JsonObject;

/** Personal, persistent social memory. Communication requires real local contact, not an Anchor census. */
public final class FamilyColonyState {
  public static final long MEETING_INTERVAL = 1200,
      MEETING_DURATION = 200,
      DECLINE_WINDOW = 600,
      CONSENSUS_WINDOW = 160;
  public UUID group;
  public Vec3 site, proposal;
  public double quality, food, proposalQuality, proposalFood;
  public long revision, changedAt, proposalAt, nextMeeting, meetingUntil, badSince = -1, lastReward;
  public String reason = "No known family", proposalReason = "";
  private String decline = "";
  private final LinkedHashMap<UUID, Long> contacts = new LinkedHashMap<>(),
      votes = new LinkedHashMap<>();
  private double restCredit;

  public static boolean related(
      UUID a, UUID am, UUID af, UUID ap, UUID b, UUID bm, UUID bf, UUID bp) {
    return a.equals(bm)
        || a.equals(bf)
        || b.equals(am)
        || b.equals(af)
        || b.equals(ap)
        || a.equals(bp)
        || am != null && am.equals(bm)
        || af != null && af.equals(bf);
  }

  public void found(UUID founder, Vec3 occupied, double score, double observedFood, long now) {
    if (site != null) return;
    group = founder;
    site = occupied;
    quality = CellResources.clamp(score);
    food = Math.max(0, observedFood);
    revision = 1;
    changedAt = now;
    nextMeeting = now;
    reason = "Family meeting site established from occupied habitat";
  }

  public void contact(UUID other, long now) {
    contacts.remove(other);
    contacts.put(other, now);
    while (contacts.size() > 16) contacts.remove(contacts.keySet().iterator().next());
  }

  public int nearby(long now) {
    return (int) contacts.values().stream().filter(t -> now >= t && now - t <= 80).count();
  }

  public boolean comfortable(Vec3 position, long now) {
    return site != null
        && position.distanceToSqr(site) <= 9
        && nearby(now) > 0
        && decline.isEmpty();
  }

  public boolean due(long now) {
    return site != null && now >= nextMeeting;
  }

  public void arrived(long now) {
    if (now < nextMeeting) return;
    meetingUntil = now + MEETING_DURATION;
    nextMeeting = now + MEETING_INTERVAL;
  }

  public boolean meeting(long now) {
    return now < meetingUntil;
  }

  public boolean reward(long now) {
    if (now - lastReward < 200) return false;
    lastReward = now;
    return true;
  }

  public int restBonus(double elapsed, double normalRate) {
    restCredit += Math.max(0, elapsed) * normalRate * .10;
    int n = (int) Math.floor(restCredit);
    restCredit -= n;
    return n;
  }

  public void observe(Vec3 position, double score, double observedFood, double threat, long now) {
    if (site == null || position.distanceToSqr(site) > 9) return;
    String bad =
        threat >= .35
            ? "Unsafe family site"
            : score < quality - .08
                ? "Habitat deteriorated"
                : food > .05 && observedFood < food * .25 ? "Nearby observed food depleted" : "";
    if (bad.isEmpty()) {
      food = Math.max(food, observedFood);
      badSince = -1;
      decline = "";
      return;
    }
    if (badSince < 0) badSince = now;
    decline = bad;
  }

  public boolean relocationNeeded(long now) {
    return badSince >= 0 && now - badSince >= DECLINE_WINDOW;
  }

  public String declineReason() {
    return decline;
  }

  public void propose(UUID observer, Vec3 occupied, double score, double observedFood, long now) {
    if (site == null
        || occupied.distanceToSqr(site) <= 9
        || score < .3
        || score < quality + .01 && !relocationNeeded(now)) return;
    if (proposal == null || score > proposalQuality + .01) {
      proposal = occupied;
      proposalQuality = score;
      proposalFood = observedFood;
      proposalAt = now;
      proposalReason = decline.isEmpty() ? "Collective move to better observed habitat" : decline;
      votes.clear();
    }
    if (proposal.distanceToSqr(occupied) <= 4) vote(observer, now);
  }

  private void vote(UUID observer, long now) {
    votes.put(observer, now);
    while (votes.size() > 16) votes.remove(votes.keySet().iterator().next());
  }

  public void share(UUID self, FamilyColonyState other, long now, boolean mayMove) {
    if (site == null || other.site == null) return;
    boolean otherWins =
        other.revision > revision
            || other.revision == revision
                && (other.changedAt > changedAt
                    || other.changedAt == changedAt && group.compareTo(other.group) > 0);
    UUID root = group.compareTo(other.group) <= 0 ? group : other.group;
    group = root;
    if (otherWins) {
      site = other.site;
      quality = other.quality;
      food = other.food;
      revision = other.revision;
      changedAt = other.changedAt;
      reason = other.reason;
      nextMeeting = now;
      proposal = null;
      votes.clear();
      badSince = -1;
      decline = "";
    }
    if (!mayMove) return;
    if (site.distanceToSqr(other.site) <= 4 && other.relocationNeeded(now)) {
      badSince = other.badSince;
      decline = other.decline;
    }
    if (other.proposal != null
        && (proposal == null || other.proposalQuality > proposalQuality + .01)) {
      proposal = other.proposal;
      proposalQuality = other.proposalQuality;
      proposalFood = other.proposalFood;
      proposalAt = other.proposalAt;
      proposalReason = other.proposalReason;
      votes.clear();
    }
    if (proposal != null && other.proposal != null && proposal.distanceToSqr(other.proposal) <= 4) {
      other.votes.forEach(votes::put);
      while (votes.size() > 16) votes.remove(votes.keySet().iterator().next());
      if (relocationNeeded(now) || proposalQuality >= quality + .01) vote(self, now);
      votes.entrySet().removeIf(e -> now - e.getValue() > 600);
      if (votes.size() >= 2 && now - proposalAt >= CONSENSUS_WINDOW) {
        site = proposal;
        quality = proposalQuality;
        food = proposalFood;
        revision = Math.max(revision, other.revision) + 1;
        changedAt = now;
        reason = proposalReason;
        proposal = null;
        votes.clear();
        nextMeeting = now;
        badSince = -1;
        decline = "";
      }
    }
  }

  public Vec3 formation(UUID id) {
    if (site == null) return null;
    double angle = Math.floorMod(id.hashCode(), 628) / 100.;
    return site.add(Math.cos(angle) * 1.2, 0, Math.sin(angle) * 1.2);
  }

  public JsonObject inspect(long now) {
    var j = new JsonObject();
    j.addProperty("Family colony", group == null ? "Not established" : group.toString());
    j.addProperty("Meeting site", site == null ? "none" : site.toString());
    j.addProperty("Known family members", contacts.size());
    j.addProperty("Nearby family", nearby(now));
    j.addProperty("Next reunion (ticks)", Math.max(0, nextMeeting - now));
    j.addProperty("Site change", reason);
    j.addProperty("Relocation concern", decline);
    j.addProperty("Proposal", proposal == null ? "none" : proposal.toString());
    j.addProperty("Local votes", votes.size());
    return j;
  }

  public List<UUID> knownMembers() {
    return List.copyOf(contacts.keySet());
  }

  public void save(CompoundTag root) {
    var t = new CompoundTag();
    if (group != null) t.putUUID("Group", group);
    point(t, "Site", site);
    point(t, "Proposal", proposal);
    t.putDouble("Quality", quality);
    t.putDouble("Food", food);
    t.putDouble("ProposalQuality", proposalQuality);
    t.putDouble("ProposalFood", proposalFood);
    t.putLong("Revision", revision);
    t.putLong("ChangedAt", changedAt);
    t.putLong("ProposalAt", proposalAt);
    t.putLong("NextMeeting", nextMeeting);
    t.putLong("MeetingUntil", meetingUntil);
    t.putLong("BadSince", badSince);
    t.putLong("LastReward", lastReward);
    t.putDouble("RestCredit", restCredit);
    t.putString("Reason", reason);
    t.putString("ProposalReason", proposalReason);
    t.putString("Decline", decline);
    var list = new ListTag();
    contacts.forEach(
        (id, when) -> {
          var row = new CompoundTag();
          row.putUUID("Id", id);
          row.putLong("When", when);
          list.add(row);
        });
    t.put("Contacts", list);
    root.put("FamilyColony", t);
  }

  public void load(CompoundTag root) {
    if (!root.contains("FamilyColony")) return;
    var t = root.getCompound("FamilyColony");
    group = t.hasUUID("Group") ? t.getUUID("Group") : null;
    site = point(t, "Site");
    proposal = point(t, "Proposal");
    quality = CellResources.clamp(t.getDouble("Quality"));
    food = CellResources.safe(t.getDouble("Food"));
    proposalQuality = CellResources.clamp(t.getDouble("ProposalQuality"));
    proposalFood = CellResources.safe(t.getDouble("ProposalFood"));
    revision = t.getLong("Revision");
    changedAt = t.getLong("ChangedAt");
    proposalAt = t.getLong("ProposalAt");
    nextMeeting = t.getLong("NextMeeting");
    meetingUntil = t.getLong("MeetingUntil");
    badSince = t.getLong("BadSince");
    lastReward = t.getLong("LastReward");
    restCredit = Math.max(0, Math.min(.999, t.getDouble("RestCredit")));
    reason = t.getString("Reason");
    proposalReason = t.getString("ProposalReason");
    decline = t.getString("Decline");
    contacts.clear();
    votes.clear();
    var list = t.getList("Contacts", 10);
    for (int i = 0; i < Math.min(16, list.size()); i++) {
      var row = list.getCompound(i);
      if (row.hasUUID("Id")) contacts.put(row.getUUID("Id"), row.getLong("When"));
    }
  }

  private static void point(CompoundTag t, String k, Vec3 p) {
    if (p != null) {
      t.putDouble(k + "X", p.x);
      t.putDouble(k + "Y", p.y);
      t.putDouble(k + "Z", p.z);
    }
  }

  private static Vec3 point(CompoundTag t, String k) {
    if (!t.contains(k + "X")) return null;
    var p = new Vec3(t.getDouble(k + "X"), t.getDouble(k + "Y"), t.getDouble(k + "Z"));
    return Double.isFinite(p.x + p.y + p.z) ? p : null;
  }
}
