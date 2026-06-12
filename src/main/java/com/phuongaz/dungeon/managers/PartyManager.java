package com.phuongaz.dungeon.managers;

import com.phuongaz.dungeon.models.Party;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;


public final class PartyManager {
    private final Map<UUID, Party> playerToParty = new ConcurrentHashMap<>();

    public Optional<Party> getParty(UUID playerId) {
        return Optional.ofNullable(playerToParty.get(playerId));
    }

    public boolean isInParty(UUID playerId) {
        return playerToParty.containsKey(playerId);
    }

    public Party createParty(UUID leaderId) {
        Party party = new Party(leaderId);
        playerToParty.put(leaderId, party);
        return party;
    }

    public boolean disbandParty(UUID leaderId) {
        Party party = playerToParty.get(leaderId);
        if (party == null || !party.isLeader(leaderId)) return false;
        for (UUID member : new ArrayList<>(party.getMemberIds())) {
            playerToParty.remove(member);
        }
        return true;
    }

    public boolean invite(UUID leaderId, UUID targetId) {
        Party party = playerToParty.get(leaderId);
        if (party == null || !party.isLeader(leaderId)) return false;
        if (isInParty(targetId)) return false;
        party.addInvite(targetId);
        return true;
    }

    public boolean join(UUID targetId, UUID leaderId) {
        Party party = playerToParty.get(leaderId);
        if (party == null) return false;
        if (!party.hasInvite(targetId)) return false;
        party.removeInvite(targetId);
        party.addMember(targetId);
        playerToParty.put(targetId, party);
        return true;
    }

    public boolean leave(UUID playerId) {
        Party party = playerToParty.get(playerId);
        if (party == null) return false;
        if (party.isLeader(playerId)) {
            return disbandParty(playerId);
        }
        party.removeMember(playerId);
        playerToParty.remove(playerId);
        return true;
    }

    public List<Player> onlineMembers(UUID anyMemberId) {
        return getParty(anyMemberId)
            .map(p -> p.getMemberIds().stream()
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .filter(Player::isOnline)
                .toList())
            .orElseGet(List::of);
    }
}

