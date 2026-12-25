---
navigation:
  title: "Futures Machine"
  icon: mio_icif:producer/block_future_elc
  parent: machines.md
  position: 29
item_ids:
  - mio_icif:producer/block_future_elc
  - mio_icif:normal/item_portable_futures_trader
  - mio_icif:normal/item_coin
  - mio_icif:normal/item_intelligence
  - mio_icif:normal/item_modify
---

# Futures Machine

<Row>
  <BlockImage id="mio_icif:producer/block_future_elc" scale="3" />
</Row>

## Function

The Futures Machine opens the exchange of the server: one market for all players and all machines.
Each action costs the EU of one trade.

- **Market**: the datapack commodities, which the market itself buys and sells, and player listings, which only players trade. The chart shows daily candles with volume, the 5-day mean and the fundamental value (from the UU-matter value).
- **Order book**: an order trades with the best orders of other players first, then with the market. An order that does not fill can wait in the book for 7 days. Orders of one player or one team never trade with each other.
- Since 0.1.10.33 an instant sale to the market may name a limit under the price band (it is paid what the market's bid pays); orders that rest in the book stay within the band.
- Since 0.1.10.35 an order that waits in the book lasts 72 hours of server time (before: 7 market days); the Orders tab shows the hours left. Orders placed before keep their days.
- **Treasury**: the market sells only what it bought before, plus a small daily import at a higher price. When a commodity runs short, the market posts a bounty for it (Bounties tab) and, while a normal or advanced bounty needs it, sells it at no less than the bounty's reward per item (since 0.1.10.33; before, it did not sell it at all), so buying it to deliver earns nothing.
- Since 0.1.10.34 the market buys a few goods back for much less than it sells them (their bid price): carbon plate, refined iron ingots, circuit boards and advanced alloy ingots, which are cheap to make from other goods of the market, so buying the materials and selling the product back earns little.
- Since 0.1.10.35 those bid prices lie halfway between selling the materials to the market and buying them from it (refined iron ingot 205, circuit board 760, advanced alloy ingot 665), and the market never pays more for them than their materials cost to buy from it that day, so buying the materials, making the product and selling it back earns nothing. Raw iron, raw copper and raw gold are only bought by the market (grinding a raw ore doubles it, so buying them paid); sell them, or trade them with other players in the order book.
- **Commissions**: ask other players for items and pay coins, items or UU-matter. The reward is held until delivery. When several players ask for the same item, it gets listed on the exchange.
- Since 0.1.10.33 a commission with an item or UU-matter reward takes deliveries in whole lots, so every lot pays whole reward items: 64 items for 16 diamonds take lots of 4 items (1 diamond each), or all that is left. The tooltip of the row shows the lot.
- **Hours** (since 0.1.10.35): a commission lasts 1 to 168 hours of server time (- and + step through 1, 3, 6, 12, 24, 48, 72 and 168; 24 to start). The board shows the time left, red under 3 hours, and lists the commissions that end first at the top. When it ends, the unpaid reward returns to the requester's mailbox. New commissions are announced in the chat; Notice, at the top of the form, switches that off for you. Commissions posted before keep their days.
- **Player shops** (since 0.1.10.35, Shops and My shop at the top of the Commissions tab): post standing offers that trade again and again: Swap (your goods for the customer's items), Sell (your goods for coins) or Buy (the customer's items for your coins). The goods or coins of the stock are set aside when you post or restock; customers take x1, xN or Max at once and pay from the inventory or from the container in the settlement slot. Items customers paid wait in the shop's storage (54 stacks together with the stock) until you Collect them; coins of sales go to your coin account. A new offer costs 50 coins and each offer pays 10 coins of upkeep every market week from your coins (an offer that cannot pay is paused until you resume it); the market fee of a coin trade is taken as usual. At most 12 offers. The list shows last the shops whose owner was away on 7 days the server ran; after 30 such days the shop closes and its stock, coins and proceeds go to the owner's mailbox (with a message at the next login). Filter lists only the shops that trade an item you click.
- **Shop upkeep** (since 0.1.10.42): the upkeep falls due every 24 hours of server time (shopUpkeepHours) instead of every market week (about 2 h 20 min), and a shop pays at most 60 coins per period (shopUpkeepMaxPerShop; 0 = no cap), shared evenly by its offers: 12 offers pay 5 coins each. A shop of 12 offers paid about 1,234 coins in 24 hours before, 60 now. Resuming an unpaid offer pays its share. A shop of an older version starts its first period at the update.
- **Futures**: cash-settled contracts for 3 or 7 days. The contract price already includes the expected price movement (events too), so futures only pay off when you foresee more than the market.
- **Futures limits** (since 0.1.10.42): orders of the same commodity, side and expiry day are one position row; you hold at most 16 rows (before: 8 contracts). Inside a row every order keeps its own price, so a row settles exactly like the orders it holds; the row shows their average price and how many there are. One order holds max(1,024, 1,000,000 / contract price) items, at most 65,536 (1,024 from a contract price of 976 coins up). In multiplayer the collateral of all your open futures stays within futuresMaxOpenCollateral (5,000,000 by default; 0 = no cap; single player: no cap). The positions are always on screen (beside the contracts from 448 px wide, else under them) under the header "Positions N/16 - collateral X / 5M"; a contract that cannot open says why in its tooltip.
- **Mailbox**: what the exchange owes you (sales, refunds, items that did not fit). Collect it in the Orders and Mail tab.
- **Sell page**: put items in the sell box (shift-click, or Fill takes every sellable stack outside the hotbar). The page shows what each commodity pays now and at the daily auction. Sell now, or give the items to the auction: it sells them together with everyone's at the change of the market day, so the order of the sellers does not matter. What stays in the box comes back when you close the panel.
- **Bounties**: the market posts system bounties in three tiers. Normal: a commodity it lacks, every day, for 3 days, reward 1.15 times the value. Advanced: a set of goods, two or three a week, for 7 days, reward 1.3 times; in multiplayer one player may deliver at most half of it until its last day. Special: a rare item, now and then, with a rare reward. Rewards are coins, goods of the market's stock, UU-matter or items made within a weekly limit; rare items delivered to special bounties go to a vault and pay later ones. Press Deliver to hand over what you carry: you are paid at once in proportion, or by contribution when the bounty says so. In single player you can complete every bounty alone.
- Since 0.1.10.33 the daily requests skip items that do not stack and ask at most two stacks of items that stack below 64; datapack bounty tables ask at most eight inventory slots of an item. A delivery that hands over nothing, or not all, says what is still needed.
- **Days and rarity** (since 0.1.10.34): each bounty has a rarity that sets how long it stays open: common 3-7 days (the daily requests), uncommon 2-5, rare 1-4, legendary 1-3 (special bounties). A large one gets at least 2 days from 8,000 coins of value, 3 from 16,000 and so on. A bounty open for fewer than 4 days pays a rush bonus of 5 % for each missing day (1 day: +15 %). The row shows the rarity and the bonus. Requests are valued halfway between the market's selling and buying price (before: the selling price).
- **Claim** (since 0.1.10.34): Claim, under Deliver, reserves a normal or advanced bounty: only you and your team can deliver to it. You hold one claim at a time; a bounty somebody delivered to already cannot be claimed; a claim with one day left adds a day (once per bounty). Abandon gives it back, and you cannot claim again that market day. The claim of a player away for two whole market days is given back at the next change of day. Special bounties cannot be claimed.
- **Refresh** (since 0.1.10.34, top right of the board): replaces the normal requests that nobody claimed or delivered to with as many new ones, never the same items. It costs 5 % of their rewards, at least 500 coins, and twice as much each further time: three times a market day per player, 5 minutes apart. When nothing new could be posted it is refused before you pay.
- **More players, more bounties** (since 0.1.10.34): the board grows with the active players (online, or used the exchange in the last three market days): normal requests open 3-5 with one player, 5-7 with two, 8-10 with four, 14-16 with eight (up to 16-18), more advanced bounties a week, more special ones at a time, and higher weekly limits of made items and UU-matter. During the day, when requests were completed, the board posts a new one after 6 minutes with one player online, 4 with two, 2.4 with four (at least 1 minute), up to 6 normal postings a market day and 4 more for each other active player. The budget tooltip shows the players, the postings and the next refill.
- **Settlement**: put a shulker box, a backpack, an AE2 storage cell or a container of UU-matter into the slot of the Settlement page. Its commodities sell now or at the daily auction like the sell box, its plain items deliver to bounties and commissions, its UU-matter goes onto your account, and purchases of the selected market can go straight into it. The container comes back when you close the panel. AE2 is optional.
- **UU-matter board**: players trade UU-matter of their accounts for coins on the market "UU-matter (lots of 100 mB)": one unit is 100 mB, the price is in coins per 100 mB, with the usual order book, fee and resting orders. The market itself never buys or sells UU-matter, so the board cannot turn energy into coins.
- **Scrap sink**: with "Rest to scrap" on the sell or settlement page, what an instant sale leaves goes to the recycler when the market pays almost nothing for it (the next bid below 5 % of the price or below 1 coin): scrap at the IC2 recycler's rate, 1 for 8 items. The coins of the sale stay the same.
- **Stabiliser** (off unless the server turns it on): when the market creates more coins in 7 days than its target, the sell depths and the daily allowance shrink a little each day; small sales keep nearly their price. The Treasury tab shows its state.
- **ID card**: use a blank card to make it your personal card; using it anywhere opens your account (mailbox, orders, auction orders, cancel; refunds go to the mailbox) and the delegate cards you wrote at your Trade Terminals.
- **Coin account**: the coins the exchange keeps for you (the coins of the mailbox). Deposit the coins of the inventory or of the settlement container, and withdraw them, in the Orders and Mail tab (amount 0 = all). Purchases, buy orders, commissions and futures collateral take from the inventory and the account together. In bank mode sales and payouts go to the account and payments take from it first, so large trades do not fill the inventory.
- **Minimum price**: the sell and settlement pages take a minimum, in percent of the bid without pressure or in coins per item. An instant sale sells of each commodity the most items whose own price is still at least the minimum, in one batch, and pays the sum at once; the page shows what each commodity sells for before you click. In the order panel a sale can name its limit in percent (the c / % button), and the panel shows what the market part of the sale pays now.
- **Number fields**: a click selects the number, so typing replaces it; the mouse wheel and the arrow keys change it (Shift: 64, Ctrl: 10).
- **Treasury reserve** (since 0.1.10.35): the fees of order-book trades, commissions, shops and the bounty refresh go into a reserve instead of being destroyed, and the coins of bounties are paid from it before new coins are made. The reserve holds at most 4 market weeks of normal bounty coins (772,800 with one player); fees above that are destroyed. The Treasury tab shows the reserve and its cap; its tooltip shows this market week's fees in, payments and new bounty coins. The ledger counts coins into and out of circulation as before (a fee leaves circulation, a payment from the reserve comes back).
- **Wealth ranking** (since 0.1.10.42, Ranking at the top of the Treasury tab; also a tab of the Trade Terminal): the players of the server by total assets (coins on the account and carried, UU-matter, the goods of the mailbox, shop, auction, sell orders and commission rewards at the market's bid, the coins held for buy orders, commissions and shop purchases, and what the open futures pay at today's price; coins in chests and items outside the exchange do not count), or by this market week's net trade, futures profit or bounty deliveries. It lists the top 10 and your place; Hide name keeps your name out of it (others see "anonymous"). It is counted again at most every 10 seconds. Commands: /mio_icif market wealth [total|trade|futures|bounty], wealth hide or show; operators: wealth player followed by a player name (the assets by part) and wealth refresh. The server setting wealthRanking (true) turns it off.
- **Treasury bonds** (since 0.1.10.43, Bonds at the top of the Treasury tab): lend coins to the treasury for 7 or 28 market days, 1,000 coins a unit. The weekly rate is fixed when you buy: with the stabiliser on 0.5 % + 1.5 % x (net issue of the last 7 days / target - 1), between 0.2 % and 2.0 %, so bonds pay more the more coins the server issues above its target; with the stabiliser off a fixed 0.5 %. At maturity the principal and the interest go to your coin account (28 days at 0.5 % a week pay 2 %). An early exit pays the principal less 2 % and no interest. A player holds at most 1,000,000 coins of bonds (bondMaxPerPlayer); all bonds together at most 25 % of the stabiliser's money supply estimate (bondMaxSupplyPercent): above it no new bonds are sold. The principal is out of circulation until it comes back (the ledger and the stabiliser count it so); the interest comes from the treasury reserve first, the rest is new coins. Commands: /mio_icif market bonds; operators: bonds all.
- **Treasury fund** (since 0.1.10.43, Fund at the top of the Treasury tab): units of 1,000 coins, without a daily price, that share what the treasury realised in each market week. Profit: stock sold to players above what the market paid for it, and the import fees; loss: stock sold below its cost and stock paid out as bounty rewards (at its cost). The investors' share is the invested principal / (invested principal + the cost of the treasury stock), at most 50 %; the principal counts by the days of the week it was in. A profit week pays half of the investors' share as dividends to the coin accounts (the rest of the profit stays destroyed); a loss week takes the investors' share from their principal. A subscription is paid at once and joins at the next market day (until then Cancel waiting gives it back); units stay at least 7 market days; Redeem books units to be paid 7 market days later less a fee of 1 % (to the reserve) and cannot be taken back. The Fund page shows this week's profit and loss so far and the last 8 weeks with your part. The wealth ranking counts bonds and fund units in the total assets (Bonds and fund). Commands: /mio_icif market fund; operators: fund all.
- **Small windows** (since 0.1.10.33): the panel fits every window from 426 x 240 (after the GUI scale). The account line (market day, coins, account, UU-matter) is the status bar at the bottom; long lists scroll with the mouse wheel and say how many entries are not shown; a text that does not fit uses short numbers (1.73M) and shows all of it as tooltip, and a number is never cut. On narrow windows the tabs use short names, the last trades are not shown and the bounty budgets are the tooltip of the board title.

## Futures Trader villager

Place a Futures Machine where an unemployed adult villager can reach it. During the day, one villager can claim each machine and become a Futures Trader. Right-click the villager to trade with emeralds or Industrial Coin items in the standard villager trading screen. Every Journeyman Futures Trader offers an <ItemLink id="mio_icif:normal/item_intelligence" /> for sale.

## Portable Futures Trader (0.1.10.38)

<Row>
  <ItemImage id="mio_icif:normal/item_portable_futures_trader" scale="2" />
</Row>

- Right-click the <ItemLink id="mio_icif:normal/item_portable_futures_trader" /> to open this panel anywhere: all tabs, the sell box and the settlement slot work as on the machine.
- Each action costs the same EU fee, paid from the trader's charge (tier 2, 100,000 EU).
- **Data plan**: the trader needs a paid plan, 200 Industrial Coins for 30 market days (server config `portableTraderPlanCoins` and `portableTraderPlanDays`). Opening it after the plan ran out pays the next period from your coin account and inventory; without the coins it does not open. The plan belongs to you, not to the item.
- The market day now also advances without a loaded Futures Machine or Trade Terminal.
- Ten basic machines are traded on the market and can appear in bounties: basic machine hull, macerator, extractor, compressor, electric furnace, recycler, thermal generator, geothermal generator, solar generator and BatBox. A machine with stored contents (picked up with a wrench) is not accepted.

## Technical data

<SiSpecs id="mio_icif:producer/block_future_elc" />

## Procedure

1. Connect an LV cable to the machine.
2. Open the GUI and pick a market in the watchlist on the left.
3. In the order panel on the right, choose Buy or Sell, Now or Order, the limit price and the quantity.
4. Click the place button. Collect sales and refunds in the Orders and Mail tab.

## Notes

- Selling to the market has no item limit. Each item you sold of a commodity today, and each item everyone sold that the market has not passed on yet, lowers the bid; half of that sell pressure leaves each day. Small sales get almost the full price, bulk sales a lower average price.
- In multiplayer the market pays each player at most 50,000 coins a day for sales (unused coins are kept up to 3 days). Buying from the market has no daily limit; its stock limits it.
- Player listings of complex items (by default 3 crafting steps or more) trade in UU-matter (mB). Deposit UU-matter from cells or buckets in the Orders and Mail tab.
- Market events change the price trend for a number of days.
- Some commodities stay locked until you get the advancement.
- Operators can check the exchange with /mio_icif market audit, and price a sale (simulate), look for recipe loops (arbitrage), compare prices with UU-matter values (calibrate) and see the coins created and destroyed (ledger) with /mio_icif market.
- Since 0.1.10.33 the market day counts the days the world lived: setting the world's time back moves it one day on (before, the market day went back with it and its bounties, orders and limits broke). /mio_icif market day shows the market day, the world day and the latest record; /mio_icif market day repair (it also runs at every load) moves a market that an older version set back up to its latest record, together with the records made since, which keep their remaining days.
- Operators can list, post and cancel bounties and see the datapack problems and the economy settings with /mio_icif bounty. Pack makers set bounty tables, reward pools, listings that are open from the start and economy defaults in the datapack folder data/(namespace)/si_exchange; a value changed in the server config wins.
- Since 0.1.10.34 the server config (or economy.json) sets bountyRandomDays (off: the fixed days of the tiers, no rush bonus), bountyMinDays and bountyMaxDays (the range of the drawn days, 1-7) and bountyAcceptMax (claims a player may hold, 1).
- Since 0.1.10.35 the server config (or economy.json) sets commissionDefaultHours (24) and commissionMaxHours (168), orderHours (72), reserveWeeks (4; 0 = no reserve, fees are destroyed as before), shopsEnabled (true), shopMaxOffers (12), shopStacks (54), shopOfferFee (50), shopUpkeepPerWeek (10), shopIdleDays (7) and shopCloseDays (30).
- Since 0.1.10.42 the server config (or economy.json) also sets shopUpkeepHours (24), shopUpkeepMaxPerShop (60), futuresMaxOpenCollateral (5,000,000; multiplayer only) and wealthRanking (true). shopUpkeepPerWeek (10) keeps its name and is now the upkeep of an offer per period.
- Since 0.1.10.43 the server config (or economy.json) also sets bondsEnabled (true), bondMaxPerPlayer (1,000,000 coins; 0 = no cap), bondMaxSupplyPercent (25; 0 = no cap) and treasuryFund (true).
- Use an <ItemLink id="mio_icif:normal/item_intelligence" /> to read the current event of a random commodity.
- Hold a <ItemLink id="mio_icif:normal/item_modify" /> and put a commodity in the off hand: using it sets a new price for today. It works once.

## Recipe

<RecipesFor id="mio_icif:producer/block_future_elc" fallbackText="-" />
