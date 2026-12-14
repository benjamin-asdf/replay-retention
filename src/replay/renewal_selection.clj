(ns replay.renewal-selection
  "Version 2: selection as differential renewal, with no referee.

  In version 1 (replay.retention) a comparison function decided which of parent
  and variant is kept. Here nothing decides. Both alternatives at the branched
  digit go on being worn; each is renewed only in rounds where its own vehicle
  succeeds in the environment. An alternative not renewed for `max-age` rounds is
  gone. Whichever lasts becomes the digit. Selection is then nothing but
  which alternative is replayed more, as the essay puts it.

  A vehicle built from recipe r succeeds with probability f(r)^k, f the fraction
  of digits matching the environment. The shared digits are renewed every round
  as in version 1 (digital snap for :recipe, none for :fire).

  Conditions:
    :referee  version 1 learning (a comparison picks the winner), for reference
    :absolute each alternative renewed when its own vehicle succeeds (f^k);
              first attempt, fails: near chance nothing succeeds, both fade
    :recipe   one renewal per round at the branched digit, shared by parent and
              variant in proportion to vehicle success; digital Sigma
    :fire     as :recipe, no Sigma
    :blind    as :recipe, but the budget is split 50/50 regardless of the
              vehicles: the machinery without the environment. Any knowledge
              here would have to come from the machinery (design).

  Run: clojure -J-Xmx2g -M -m replay.renewal-selection"
  (:require [replay.retention :as v1])
  (:import (java.util SplittableRandom)))

(set! *warn-on-reflection* true)

(def defaults
  (merge v1/defaults
         {:learn-rounds 30000 :max-age 5 :k 8 :lineages 40}))

(defn- renew! [^doubles v ^SplittableRandom rng ^double sigma digital?]
  (dotimes [i (alength v)]
    (let [x (+ (aget v i) (* sigma (v1/gauss rng)))]
      (aset v i (if digital? (if (> x 0.5) 1.0 0.0) x)))))

;; Vehicle success weight. :blind ignores the environment.
(defn- weight ^double [condition ^double f {:keys [k]}]
  (if (= condition :blind) 1.0 (Math/pow f (double k))))

(defn- renewed
  "Which alternatives get renewed this round: [b? c?].
  :absolute — each is renewed if its own vehicle succeeds (probability f^k).
  otherwise — one renewal per round at the branched digit (a limited budget),
              given to b or c in proportion to their vehicles' success."
  [^SplittableRandom rng condition fb fc opts]
  (let [wb (weight condition fb opts) wc (weight condition fc opts)]
    (if (= condition :absolute)
      [(< (.nextDouble rng) wb) (< (.nextDouble rng) wc)]
      (let [b? (< (.nextDouble rng) (/ wb (+ wb wc)))] [b? (not b?)]))))

(defn learn-by-renewal!
  "Mutates v. Returns {:episodes n :lost n}: branch episodes finished, and
  episodes where both alternatives faded (the digit is then lost to noise)."
  [condition ^doubles v ^booleans env ^SplittableRandom rng
   {:keys [learn-rounds sigma-wear max-age] :as opts}]
  (let [L (alength v) sw (double sigma-wear) max-age (long max-age)
        digital? (not= condition :fire)]
    (loop [r 0 pos -1 age-b 0 age-c 0 episodes 0 lost 0]
      (if (= r (long learn-rounds))
        {:episodes episodes :lost lost}
        (do
          (renew! v rng sw digital?)
          (if (neg? pos)
            ;; blind variation: open a branch at a random digit
            (recur r (.nextInt rng (int L)) 0 0 episodes lost)
            (let [b (aget v pos)
                  c (if (> b 0.5) 0.0 1.0)
                  fb (v1/match-fraction v env)
                  _ (aset v pos c)
                  fc (v1/match-fraction v env)
                  _ (aset v pos b)
                  [rb rc] (renewed rng condition fb fc opts)
                  age-b (if rb 0 (inc age-b))
                  age-c (if rc 0 (inc age-c))
                  b-gone (> age-b max-age)
                  c-gone (> age-c max-age)]
              (cond
                (and b-gone c-gone)
                (do (aset v pos (if (.nextBoolean rng) 1.0 0.0))
                    (recur (inc r) -1 0 0 (inc episodes) (inc lost)))
                b-gone (do (aset v pos c) (recur (inc r) -1 0 0 (inc episodes) lost))
                c-gone (recur (inc r) -1 0 0 (inc episodes) lost)
                :else (recur (inc r) pos age-b age-c episodes lost)))))))))

(defn summarize [condition opts]
  (let [{:keys [L lineages seed]} opts
        runs (for [i (range lineages)]
               (let [rng (SplittableRandom. (+ (long seed) (* 1000003 (long i))))
                     env (boolean-array (repeatedly L #(.nextBoolean rng)))
                     v (double-array (repeatedly L #(if (.nextBoolean rng) 1.0 0.0)))
                     stats (if (= condition :referee)
                             (do (v1/learn! :recipe v env rng opts) {:episodes 0 :lost 0})
                             (learn-by-renewal! condition v env rng opts))
                     k0 (v1/knowledge-bits (v1/match-fraction v env) L)
                     retain-as (if (= condition :fire) :fire :recipe)]
                 (assoc stats :k0 k0
                        :half-life (if (< k0 1.0) 0
                                       (v1/half-life retain-as v env rng k0 opts)))))
        mean (fn [k] (/ (double (reduce + (map k runs))) (count runs)))]
    {:condition condition :sigma-wear (:sigma-wear opts)
     :learned-bits (mean :k0) :episodes (mean :episodes) :lost (mean :lost)
     :median-half-life (v1/median (map :half-life runs)) :cap (:retain-cap opts)}))

(defn- fmt [{:keys [condition sigma-wear learned-bits episodes lost median-half-life cap]}]
  (format "| %-8s | %5.2f | %6.1f | %8.0f | %6.0f | %s |"
          (name condition) (double sigma-wear) (double learned-bits)
          (double episodes) (double lost)
          (if (>= (long median-half-life) (long cap))
            (format "> %d" (long cap))
            (format "%d" (long median-half-life)))))

(defn -main [& _]
  (println "L =" (:L defaults) "digits," (:learn-rounds defaults) "learning rounds,"
           (:lineages defaults) "lineages per row; vehicle success f^" (:k defaults)
           ", alternative gone after" (:max-age defaults) "rounds without renewal")
  (println "| learning | wear  | bits learned | episodes | lost | median half-life after selection stops (rounds) |")
  (println "|----------|-------|--------------|----------|------|------------------------------------------------|")
  (doseq [sw [0.08 0.12 0.15] c [:referee :absolute :recipe :fire :blind]]
    (println (fmt (summarize c (assoc defaults :sigma-wear sw)))))
  (println)
  (println "Growth over learning time (wear 0.08)")
  (println "| learning | learning rounds | bits learned | episodes | median half-life (rounds) |")
  (println "|----------|-----------------|--------------|----------|---------------------------|")
  (doseq [c [:recipe :blind] lr [30000 100000 300000]]
    (let [{:keys [learned-bits episodes median-half-life cap]}
          (summarize c (assoc defaults :sigma-wear 0.08 :learn-rounds lr))]
      (println (format "| %-8s | %15d | %12.1f | %8.0f | %25s |"
                       (name c) lr (double learned-bits) (double episodes)
                       (if (>= (long median-half-life) (long cap))
                         (str "> " cap) (str median-half-life))))))
  (println)
  (println "Plateau vs how sharply renewal tracks vehicle success (vehicle weight f^k; wear 0.08, 100000 rounds)")
  (println "| learning |    k | bits learned | median half-life (rounds) |")
  (println "|----------|------|--------------|---------------------------|")
  (doseq [k [8 32 128 512]]
    (let [{:keys [learned-bits median-half-life cap]}
          (summarize :recipe (assoc defaults :sigma-wear 0.08 :learn-rounds 100000 :k k))]
      (println (format "| recipe   | %4d | %12.1f | %25s |" k (double learned-bits)
                       (if (>= (long median-half-life) (long cap))
                         (str "> " cap) (str median-half-life))))))
  (shutdown-agents))
