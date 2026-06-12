package com.phuongaz.dungeon.models;

import java.time.Instant;
import java.util.*;

public final class Party {
    private final UUID leaderId;
    private final Set<UUID> memberIds = new LinkedHashSet<>();
    private final Set<UUID> pendingInvites = new HashSet<>();
    private final Instant createdAt = Instant.now();

    public Party(UUID leaderId) {
        this.leaderId = Objects.requireNonNull(leaderId, "leaderId");
        this.memberIds.add(leaderId);
    }

    public UUID getLeaderId() { return leaderId; }
    public Set<UUID> getMemberIds() { return Collections.unmodifiableSet(memberIds); }
    public Set<UUID> getPendingInvites() { return Collections.unmodifiableSet(pendingInvites); }
    public Instant getCreatedAt() { return createdAt; }

    public boolean isLeader(UUID playerId) { return leaderId.equals(playerId); }
    public boolean isMember(UUID playerId) { return memberIds.contains(playerId); }

    public boolean addInvite(UUID playerId) { return pendingInvites.add(playerId); }
    public boolean hasInvite(UUID playerId) { return pendingInvites.contains(playerId); }
    public boolean removeInvite(UUID playerId) { return pendingInvites.remove(playerId); }

    public boolean addMember(UUID playerId) { return memberIds.add(playerId); }
    public boolean removeMember(UUID playerId) { return memberIds.remove(playerId); }
}

