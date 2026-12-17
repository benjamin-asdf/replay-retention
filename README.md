# replay-retention

A toy test for the essay [Replication Without a Copy?](https://benjamin-schwerdtner.de/can-replay-be-the-replicator_en.html). It does not ask how fast a search climbs. It asks whether knowledge, once created, *causes itself to remain instantiated* (Marletto's constructor-theoretic definition) when selection stops.

## Model

- A lineage is one recipe of L = 64 digits. Each digit is held as an analog value and read as 1 above 0.5.
- Every round, **wear** adds N(0, σ) to every value.
- **Phase 1, learning (3000 rounds).** Branching under selection. A variant (the parent with one digit flipped, sharing all other digits) exists alongside its parent, and the one whose vehicle fits a hidden environment better is kept.
- **Phase 2, retention.** Selection and variation stop. Only wear and renewal continue, until the knowledge falls below half of what was learned (cap: 200,000 rounds).

Three conditions:

| condition | renewal | variation |
|---|---|---|
| `recipe` | digital Σ: each round every value snaps back to 0 or 1 | branching, parent and variant coexist |
| `fire` | no Σ: values are re-instantiated as they are, nothing snaps back | branching, parent and variant coexist |
| `inplace` | digital | the only instance is overwritten, no rival to compare |

What a lineage finds is measured in bits, L · (1 − H(f)): f is the fraction of digits that match the environment and H is the binary entropy. 0 bits means chance, 64 bits a full match. This is *candidate knowledge*: it becomes knowledge only if it keeps itself instantiated after selection stops, which is what the half-life measures. Each row covers 40 lineages: bits found is the mean, half-life the median.

## Results

```
| renewal  | wear  | bits found | median half-life after selection stops (rounds) |
|----------|-------|--------------|------------------------------------------------|
| recipe   |  0.08 |   64.0 | > 200000 |
| fire     |  0.08 |   49.8 | 438 |
| inplace  |  0.08 |    0.5 | 0 |
| recipe   |  0.10 |   64.0 | > 200000 |
| fire     |  0.10 |   47.9 | 455 |
| inplace  |  0.10 |    0.5 | 0 |
| recipe   |  0.12 |   63.8 | 9876 |
| fire     |  0.12 |   46.7 | 452 |
| inplace  |  0.12 |    0.4 | 0 |
| recipe   |  0.15 |   55.3 | 382 |
| fire     |  0.15 |   45.7 | 404 |
| inplace  |  0.15 |    0.8 | 0 |
| recipe   |  0.20 |   16.9 | 28 |
| fire     |  0.20 |   44.3 | 377 |
| inplace  |  0.20 |    0.8 | 0 |

Fire: half-life vs learning time (wear 0.12)
| renewal  | wear  | learning rounds | bits found | median half-life (rounds) |
|----------|-------|-----------------|--------------|---------------------------|
| fire     |  0.12 |             750 |         37.1 |                       133 |
| fire     |  0.12 |            3000 |         46.7 |                       452 |
| fire     |  0.12 |           12000 |         55.9 |                      1136 |
```

What this shows:

1. **With a digital Σ, retention grows without bound as wear falls**: 28 → 382 → 9,876 → more than 200,000 rounds. Fire's retention does not improve with a more accurate substrate (377–455 rounds). It is set by how long the lineage searched (133 → 452 → 1,136 rounds). Fire finds candidate knowledge but never turns it into knowledge.
2. **Without a rival there is no knowledge to keep.** In-place variation learns under one bit out of 64.
3. **Digital renewal has an error threshold.** At wear 0.20, snapping back fixes errors in, and the recipe keeps its knowledge for a shorter time than fire.

What it does not show: a toy model shows only that the conditions can be met together. It does not show that a physical system meets them. Wear is the only noise source, renewal is free, and the environment never changes.

## Version 2: selection without a referee

In version 1, a comparison function decides which of parent and variant is kept, so a referee sits outside the system. Version 2 (`src/replay/renewal_selection.clj`) removes it. Selection is only *which alternative is replayed more*:

- At the branched digit, parent and variant both keep wearing.
- Each round there is one renewal at that digit, a limited budget. It goes to parent or variant in proportion to how well their vehicles do, with weight f^k.
- An alternative that goes 5 rounds without renewal is gone. Whichever lasts becomes the digit.
- Nothing compares and nothing deletes.

Conditions: `referee` (version 1 learning, for reference); `absolute` (each alternative renewed only when its own vehicle succeeds, a failed first attempt); `recipe` (shared budget, digital Σ); `fire` (shared budget, no Σ); `blind` (budget split 50/50 whatever the vehicles do, i.e. the machinery without the environment).

```
L = 64 digits, 30000 learning rounds, 40 lineages per row; vehicle success f^ 8 , alternative gone after 5 rounds without renewal
| learning | wear  | bits found | episodes | lost | median half-life after selection stops (rounds) |
|----------|-------|--------------|----------|------|------------------------------------------------|
| referee  |  0.08 |   64.0 |        0 |      0 | > 200000 |
| absolute |  0.08 |    0.7 |     4994 |   4642 | 0 |
| recipe   |  0.08 |    9.8 |      520 |      0 | > 200000 |
| fire     |  0.08 |    3.7 |      529 |      0 | 403 |
| blind    |  0.08 |    0.7 |      478 |      0 | 0 |
| referee  |  0.12 |   64.0 |        0 |      0 | 8884 |
| absolute |  0.12 |    0.6 |     4993 |   4643 | 0 |
| recipe   |  0.12 |    8.5 |      520 |      0 | 10516 |
| fire     |  0.12 |    3.5 |      528 |      0 | 182 |
| blind    |  0.12 |    0.9 |      478 |      0 | 0 |
| referee  |  0.15 |   54.3 |        0 |      0 | 360 |
| absolute |  0.15 |    0.7 |     4994 |   4648 | 0 |
| recipe   |  0.15 |    1.5 |      537 |      0 | 0 |
| fire     |  0.15 |    3.6 |      529 |      0 | 92 |
| blind    |  0.15 |    0.8 |      478 |      0 | 0 |

Growth over learning time (wear 0.08)
| learning | learning rounds | bits found | episodes | median half-life (rounds) |
|----------|-----------------|--------------|----------|---------------------------|
| recipe   |           30000 |          9.8 |      520 |                  > 200000 |
| recipe   |          100000 |          8.8 |     1717 |                  > 200000 |
| recipe   |          300000 |          9.0 |     5129 |                  > 200000 |
| blind    |           30000 |          0.7 |      478 |                         0 |
| blind    |          100000 |          0.7 |     1588 |                         0 |
| blind    |          300000 |          0.6 |     4752 |                         0 |

Plateau vs how sharply renewal tracks vehicle success (vehicle weight f^k; wear 0.08, 100000 rounds)
| learning |    k | bits found | median half-life (rounds) |
|----------|------|--------------|---------------------------|
| recipe   |    8 |          8.8 |                  > 200000 |
| recipe   |   32 |         44.9 |                  > 200000 |
| recipe   |  128 |         64.0 |                  > 200000 |
| recipe   |  512 |         64.0 |                  > 200000 |
```

What this shows:

1. **Knowledge grows with no referee.** With the shared budget, the recipe learns 9.8 bits against 0.7 for the blind control, and keeps them for more than 200,000 rounds once selection stops. The blind control learns nothing however long it runs, so the knowledge comes from the environment through the vehicles, not from the machinery. That is condition 4, no design.
2. **How much is learned depends on how sharply renewal tracks success.** At k = 8 growth stops near 9 bits (mutation–selection balance: blind flips are more often harmful, and weak selection lets many harmful ones through). At k = 32 it stops near 45 bits, and from k = 128 on it reaches all 64.
3. **Renewal that depends only on a vehicle's own absolute success cannot start.** Near chance no vehicle succeeds, both alternatives fade, and the digit is lost to noise (about 4,640 of 4,990 episodes). Competition for a limited renewal budget does not have this problem.
4. **Weaker selection lowers the error threshold.** At wear 0.15 the referee still learns 54 bits, while renewal-selection learns 1.5: wear errors arrive faster than this selection can remove them.

How the model got here is in [DECISIONS.md](DECISIONS.md).

## Run

```
clojure -J-Xmx2g -M -m replay.retention            # version 1, about 25 s
clojure -J-Xmx2g -M -m replay.renewal-selection    # version 2, about 3 min
```

Both runs are deterministic (fixed seeds). Times are for an Intel Core i5-14600 with OpenJDK 27 and Clojure 1.12.

---

This text is generated by claude code on behalf of Benjamin Schwerdtner.
