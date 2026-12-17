# How the model got here

A log of the decisions behind this repo, in order. Each entry gives what we had, why it fell short, and what replaced it. The essays are [Replication Without a Copy?](https://benjamin-schwerdtner.de/can-replay-be-the-replicator_en.html) and [Knowledge That Stays](https://benjamin-schwerdtner.de/knowledge-that-stays_en.html).

## 1. From a yes/no conjecture to claims that can fail

The first version of the essay said the copy task is not necessary and that renewing the recipe in place is enough. Asking how Marletto would treat it, in constructor-theory terms, split that claim in two:

- **Renewal in place needs no copy.** A worn state that still determines its attribute can be restored by a dynamics that snaps back into its basin, with no second medium holding the information.
- **An error in place cannot be tried out.** For a string under point mutation, a variant has many possible parents, so the parent cannot be recovered from the variant alone. Selection needs the parent and the variant at once.

So the conjecture became: parent and variant must coexist, but they may share most of their substrate (branching). The copy task stays *possible* over Σ, since that is part of what makes Σ an information variable, but the lineage never has to carry it out.

## 2. Precedents, checked

An LLM-drafted research plan pointed to precedents for branching: Griesemer's reproducers (material overlap between parent and offspring) and the Stanford Encyclopedia's entry on replication, which states that natural selection does not require replication. Every citation was checked against its source before it went into the essay. So the essay now claims only the task-level statement and the two claims above as new.

## 3. Not a search race

The same plan came with a simulation comparing path evolution against a genetic algorithm on fitness, and our first toy model compared branching against copying on fitness and substrate. Both measured the wrong thing. The question is about the growth of knowledge, not how fast a search runs: can a lineage create knowledge, *information that causes itself to remain instantiated* (Marletto), and keep it? The essay now states four conditions for that, each with what would refute it: retention, a rival present for criticism, unbounded reach, and no design in the machinery.

## 4. Version 1: the retention test

The first condition can be measured directly: learn under selection, then stop selection and count how long what was found lasts on wear and renewal alone, in bits. What is found is only *candidate knowledge*; it counts as knowledge once it keeps itself instantiated. Result (`replay.retention`): with a digital Σ, retention grows without bound as the substrate gets more accurate. Without one (fire), it does not improve with accuracy and is set by how long the lineage learned. Variation without a rival learns nothing.

## 5. The referee problem

A second LLM-drafted state-machine model, which kept the recipe as a label and selected by hand-supplied scores, made a gap visible that version 1 shares: **selection was an outside referee**, a comparison function that picks the winner and deletes the loser. A referee is a constructor that already knows how to judge. That sits badly with condition 4 (no design), and it is not what the essay describes, where selection is "which is replayed more".

Decision: make selection *differential renewal*. Both alternatives keep wearing, and how often each is renewed depends on how its vehicle does. The loser is never deleted; it fades.

## 6. Version 2, first attempt: absolute success fails

First attempt: each alternative is renewed only in rounds where its own vehicle succeeds, with probability f^k. It fails. A lineage near chance has vehicles that almost never succeed, so both alternatives fade and the digit is lost to noise (about 4,640 of 4,990 branch episodes). Nothing can get started. It stays in the table as `absolute`.

## 7. Version 2: a shared renewal budget

The fix comes from the essays: weights have a budget, and what one gains the other loses. Each round there is one renewal at the branched digit, shared between parent and variant in proportion to their vehicles' success. Result (`replay.renewal-selection`):

- Knowledge grows with no referee, and the recipe keeps it after selection stops.
- A blind control (budget split 50/50) learns nothing, so the knowledge comes from the environment through the vehicles, not from the machinery.
- How much is learned depends on how sharply renewal tracks success: about 9 bits at k = 8, about 45 at k = 32, all 64 from k = 128 on.

## Open

- **Is a sharp budget a referee in disguise?** At large k, the proportional split acts almost like a comparison. The difference is physical: no part of the system holds both scores and decides. Each alternative only receives more or less renewal. Whether that difference matters in constructor-theoretic terms is a question for critics.
- **What sets k in a physical system?** The model takes it as given.
- **Not tested yet:** unbounded reach (condition 3) and a changing environment.

---

This text is generated by claude code on behalf of Benjamin Schwerdtner.
