(ns replay.retention
  "Retention test for 'Replication Without a Copy?'
  (https://benjamin-schwerdtner.de/can-replay-be-the-replicator_en.html).

  Question: does knowledge, once created, cause itself to remain instantiated
  without selection holding it there? Not: how fast does a search climb.

  A lineage is one recipe of L digits, each held as an analog value (read as 1
  above 0.5). Every round, wear adds N(0, sigma-wear) to every value.

  Phase 1, learning: branching under selection. A variant (parent + one flipped
  digit, sharing every other digit) coexists with its parent; the one whose
  vehicle fits a hidden environment better is kept.
  Phase 2, retention: selection and variation stop. Only wear and renewal go on.

  Renewal:
    :recipe  digital Sigma: each round every value snaps back to 0 or 1.
    :fire    no Sigma: values are re-instantiated as they are, nothing snaps back.
    :inplace digital renewal, but variation overwrites the only instance; no
             rival, so nothing can be kept or rejected. Phase 1 creates nothing.

  Knowledge is measured in bits: L * (1 - H(f)), with f the fraction of digits
  matching the environment and H the binary entropy (mutual information of a
  binary symmetric channel). 0 bits = chance, L bits = full match.

  Run: clojure -J-Xmx2g -M -m replay.retention"
  (:import (java.util SplittableRandom)))

(set! *warn-on-reflection* true)

(def defaults
  {:L 64 :learn-rounds 3000 :retain-cap 200000 :lineages 40
   :sigma-wear 0.12 :sigma-vehicle 0.002 :seed 42})

(defn- gauss ^double [^SplittableRandom rng]
  (let [u1 (max 1e-300 (.nextDouble rng)) u2 (.nextDouble rng)]
    (* (Math/sqrt (* -2.0 (Math/log u1))) (Math/cos (* 2.0 Math/PI u2)))))

(defn- match-fraction ^double [^doubles v ^booleans env]
  (let [n (alength v)]
    (loop [i 0 hits 0]
      (if (= i n)
        (/ (double hits) n)
        (recur (inc i) (if (= (> (aget v i) 0.5) (aget env i)) (inc hits) hits))))))

(defn knowledge-bits
  "Mutual information between recipe and environment, in bits."
  ^double [^double f ^long L]
  (let [h (fn [^double p] (if (or (<= p 0.0) (>= p 1.0)) 0.0
                              (- (* p (/ (Math/log p) (Math/log 2))))))
        entropy (+ (double (h f)) (double (h (- 1.0 f))))]
    (* L (- 1.0 entropy))))

(defn- wear-and-renew! [^doubles v ^SplittableRandom rng ^double sigma digital?]
  (dotimes [i (alength v)]
    (let [x (+ (aget v i) (* sigma (gauss rng)))]
      (aset v i (if digital? (if (> x 0.5) 1.0 0.0) x)))))

(defn- flipped ^double [^double x] (if (> x 0.5) 0.0 1.0))

(defn- learn!
  "Phase 1. Mutates v."
  [condition ^doubles v ^booleans env ^SplittableRandom rng
   {:keys [learn-rounds sigma-wear sigma-vehicle]}]
  (let [L (alength v) sw (double sigma-wear) sv (double sigma-vehicle)
        digital? (not= condition :fire)]
    (dotimes [_ learn-rounds]
      (wear-and-renew! v rng sw digital?)
      (let [pos (.nextInt rng (int L))
            old (aget v pos)]
        (if (= condition :inplace)
          (aset v pos (flipped old))          ;; the only instance is overwritten
          (let [fp (match-fraction v env)]
            (aset v pos (flipped old))        ;; variant: shares all digits but pos
            (when-not (> (+ (match-fraction v env) (* sv (gauss rng)))
                         (+ fp (* sv (gauss rng))))
              (aset v pos old))))))))         ;; rival lost, parent stays

(defn- half-life
  "Phase 2: rounds of wear + renewal until knowledge falls below half of k0.
  Returns retain-cap when it never does within the cap."
  [condition ^doubles v ^booleans env ^SplittableRandom rng k0
   {:keys [retain-cap sigma-wear]}]
  (let [L (alength v) sw (double sigma-wear) digital? (not= condition :fire)
        cap (long retain-cap)]
    (loop [r 0]
      (cond
        (>= r cap) cap
        (< (knowledge-bits (match-fraction v env) L) (/ (double k0) 2.0)) r
        :else (do (wear-and-renew! v rng sw digital?) (recur (inc r)))))))

(defn- median [xs] (let [s (vec (sort xs))] (nth s (quot (count s) 2))))

(defn summarize [condition opts]
  (let [{:keys [L lineages seed]} opts
        runs (for [i (range lineages)]
               (let [rng (SplittableRandom. (+ (long seed) (* 1000003 (long i))))
                     env (boolean-array (repeatedly L #(.nextBoolean rng)))
                     v (double-array (repeatedly L #(if (.nextBoolean rng) 1.0 0.0)))]
                 (learn! condition v env rng opts)
                 (let [k0 (knowledge-bits (match-fraction v env) L)]
                   {:k0 k0 :half-life (if (< k0 1.0) 0
                                          (half-life condition v env rng k0 opts))})))]
    {:condition condition :sigma-wear (:sigma-wear opts)
     :learned-bits (/ (reduce + (map :k0 runs)) (count runs))
     :median-half-life (median (map :half-life runs))
     :cap (:retain-cap opts)}))

(defn- fmt [{:keys [condition sigma-wear learned-bits median-half-life cap]}]
  (format "| %-8s | %5.2f | %6.1f | %s |"
          (name condition) (double sigma-wear) (double learned-bits)
          (if (>= (long median-half-life) (long cap))
            (format "> %d" (long cap))
            (format "%d" (long median-half-life)))))

(defn -main [& _]
  (println "L =" (:L defaults) "digits (max 64 bits),"
           (:learn-rounds defaults) "learning rounds," (:lineages defaults) "lineages per row")
  (println "| renewal  | wear  | bits learned | median half-life after selection stops (rounds) |")
  (println "|----------|-------|--------------|------------------------------------------------|")
  (doseq [sw [0.08 0.10 0.12 0.15 0.20] c [:recipe :fire :inplace]]
    (println (fmt (summarize c (assoc defaults :sigma-wear sw)))))
  (println)
  (println "Fire: half-life vs learning time (wear 0.12)")
  (println "| renewal  | wear  | learning rounds | bits learned | median half-life (rounds) |")
  (println "|----------|-------|-----------------|--------------|---------------------------|")
  (doseq [lr [750 3000 12000]]
    (let [{:keys [learned-bits median-half-life]}
          (summarize :fire (assoc defaults :learn-rounds lr))]
      (println (format "| fire     |  0.12 | %15d | %12.1f | %25d |"
                       lr (double learned-bits) (long median-half-life)))))
  (shutdown-agents))
