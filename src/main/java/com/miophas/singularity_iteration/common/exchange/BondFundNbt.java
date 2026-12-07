// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.exchange;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * 0.1.10.43 (Q9): the treasury bonds and the treasury fund in the exchange save ({@code mio_icif_exchange}, key
 * {@code BondsFund}). An older save has no key and loads none; a damaged holding or lot is dropped.
 */
final class BondFundNbt {
    private BondFundNbt() {}

    /** Holdings of all players at the most (a bound for a damaged save; purchases stop there too). */
    static final int MAX_BONDS = 262_144;
    static final String[] PL_KEYS = {"SaleProfit", "ImportFee", "SaleLoss", "BountyCost"};

    static CompoundTag save(List<BondRules.Bond> bonds, FundRules.Fund fund) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (BondRules.Bond b : bonds) {
            CompoundTag x = new CompoundTag();
            x.putLong("Id", b.id); x.putString("Owner", b.owner.toString()); x.putString("Name", b.ownerName);
            x.putLong("Units", b.units); x.putInt("Term", b.term); x.putInt("Rate", b.ratePpm);
            x.putLong("Day", b.day); x.putLong("Maturity", b.maturity);
            list.add(x);
        }
        tag.put("Bonds", list);
        CompoundTag f = new CompoundTag();
        ListTag investors = new ListTag();
        for (Map.Entry<UUID, FundRules.Investor> e : fund.investors.entrySet()) {
            FundRules.Investor i = e.getValue();
            CompoundTag x = new CompoundTag();
            x.putString("Player", e.getKey().toString()); x.putString("Name", i.name);
            x.putLong("Pending", i.pending); x.putLong("Paid", i.paid); x.putLong("Lost", i.lost);
            ListTag lots = new ListTag();
            for (FundRules.Lot l : i.lots) {
                CompoundTag t = new CompoundTag();
                t.putLong("Units", l.units); t.putLong("Principal", l.principal); t.putLong("Settled", l.settled);
                t.putLong("Redeem", l.redeemDay); t.putLong("Weight", l.weight);
                lots.add(t);
            }
            x.put("Lots", lots);
            ListTag hist = new ListTag();
            for (long[] h : i.history) {
                CompoundTag t = new CompoundTag();
                t.putLong("Week", h[0]); t.putLong("Coins", h[1]);
                hist.add(t);
            }
            x.put("History", hist);
            investors.add(x);
        }
        f.put("Investors", investors);
        ListTag pl = new ListTag();
        fund.pl.forEach((week, v) -> {
            CompoundTag t = new CompoundTag();
            t.putLong("Week", week);
            for (int k = 0; k < FundRules.KINDS; k++) t.putDouble(PL_KEYS[k], v[k]);
            pl.add(t);
        });
        f.put("Results", pl);
        f.putLong("WeightWeek", fund.weightWeek);
        f.putInt("WeightDays", fund.weightDays);
        ListTag weeks = new ListTag();
        for (FundRules.Week w : fund.history) {
            CompoundTag t = new CompoundTag();
            t.putLong("Week", w.week()); t.putLong("Profit", w.profit()); t.putLong("Loss", w.loss());
            t.putLong("Invested", w.invested()); t.putLong("StockCost", w.stockCost()); t.putInt("Share", w.sharePpm());
            t.putLong("Dividends", w.dividends()); t.putLong("Losses", w.losses()); t.putLong("Kept", w.kept());
            weeks.add(t);
        }
        f.put("Weeks", weeks);
        tag.put("Fund", f);
        return tag;
    }

    static void load(CompoundTag tag, List<BondRules.Bond> bonds, FundRules.Fund fund) {
        for (Tag t : tag.getListOrEmpty("Bonds")) {
            CompoundTag x = (CompoundTag) t;
            BondRules.Bond b = new BondRules.Bond();
            b.id = x.getLongOr("Id", 0L); b.owner = uuid(x.getStringOr("Owner", "")); b.ownerName = x.getStringOr("Name", "");
            b.units = x.getLongOr("Units", 0L); b.term = x.getIntOr("Term", 0); b.ratePpm = x.getIntOr("Rate", 0);
            b.day = x.getLongOr("Day", 0L); b.maturity = x.getLongOr("Maturity", 0L);
            if (b.owner != null && b.units > 0 && b.units <= Long.MAX_VALUE / BondRules.UNIT && BondRules.validTerm(b.term)
                && b.ratePpm >= 0 && b.ratePpm <= BondRules.MAX_PPM && bonds.size() < MAX_BONDS) bonds.add(b);
        }
        CompoundTag f = tag.getCompoundOrEmpty("Fund");
        for (Tag t : f.getListOrEmpty("Investors")) {
            CompoundTag x = (CompoundTag) t;
            UUID id = uuid(x.getStringOr("Player", ""));
            if (id == null || fund.investors.size() >= MarketRecords.MAX_PLAYERS) continue;
            FundRules.Investor i = new FundRules.Investor();
            i.name = x.getStringOr("Name", "");
            i.pending = Math.max(0, Math.min(FundRules.MAX_UNITS, x.getLongOr("Pending", 0L)));
            i.paid = Math.max(0, x.getLongOr("Paid", 0L));
            i.lost = Math.max(0, x.getLongOr("Lost", 0L));
            for (Tag u : x.getListOrEmpty("Lots")) {
                CompoundTag y = (CompoundTag) u;
                FundRules.Lot l = new FundRules.Lot();
                l.units = y.getLongOr("Units", 0L); l.principal = Math.max(0, y.getLongOr("Principal", 0L)); l.settled = y.getLongOr("Settled", 0L);
                l.redeemDay = y.contains("Redeem") ? y.getLongOr("Redeem", 0L) : -1;
                l.weight = Math.max(0, y.getLongOr("Weight", 0L));
                if (l.units > 0 && l.units <= FundRules.MAX_UNITS && i.lots.size() < FundRules.MAX_LOTS) i.lots.add(l);
            }
            for (Tag u : x.getListOrEmpty("History")) {
                CompoundTag y = (CompoundTag) u;
                if (i.history.size() < FundRules.HISTORY) i.history.addLast(new long[] {y.getLongOr("Week", 0L), y.getLongOr("Coins", 0L)});
            }
            if (!i.empty() || !i.history.isEmpty()) fund.investors.put(id, i);
        }
        for (Tag t : f.getListOrEmpty("Results")) {
            CompoundTag x = (CompoundTag) t;
            double[] v = new double[FundRules.KINDS];
            for (int k = 0; k < FundRules.KINDS; k++) {
                double c = x.getDoubleOr(PL_KEYS[k], 0.0D);
                v[k] = Double.isFinite(c) ? Math.max(0, c) : 0;
            }
            if (fund.pl.size() < 3) fund.pl.put(x.getLongOr("Week", 0L), v);
        }
        fund.weightWeek = f.contains("WeightWeek") ? f.getLongOr("WeightWeek", 0L) : Long.MIN_VALUE;
        fund.weightDays = Math.max(0, Math.min(366, f.getIntOr("WeightDays", 0)));
        for (Tag t : f.getListOrEmpty("Weeks")) {
            CompoundTag x = (CompoundTag) t;
            if (fund.history.size() >= FundRules.HISTORY) break;
            fund.history.addLast(new FundRules.Week(x.getLongOr("Week", 0L), x.getLongOr("Profit", 0L), x.getLongOr("Loss", 0L), x.getLongOr("Invested", 0L),
                x.getLongOr("StockCost", 0L), x.getIntOr("Share", 0), x.getLongOr("Dividends", 0L), x.getLongOr("Losses", 0L), x.getLongOr("Kept", 0L)));
        }
    }

    private static UUID uuid(String s) {
        try { return s == null || s.isEmpty() ? null : UUID.fromString(s); } catch (IllegalArgumentException e) { return null; }
    }
}
