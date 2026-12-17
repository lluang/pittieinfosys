;; # Lab 11: Simulation — Single-Machine Job Scheduling
;;
;; *IE 0015 Information Systems — Clojure (Noj & Clay) version of `Lab11SimulationAnswers.Rmd`*

(ns lab11-simulation-answers
  {:clay {:quarto {:title "Lab 11: Simulation"
                   :author "IE 0015 Information Systems"
                   :date "April 9-10, 2020"}}}
  (:require [tablecloth.api :as tc]
            [fastmath.stats :as stats]
            [scicloj.tableplot.v1.plotly :as plotly]
            [scicloj.kindly.v4.kind :as kind]))

;; ## Job Scheduling (10 points)
;;
;; A shop processes jobs through a single machine, currently using First-In First-Out (FIFO).
;; We evaluate three scheduling rules using bootstrap simulation:
;;
;; 1. **FIFO** — First-In First-Out (arrival order)
;; 2. **EDD** — Earliest Due Date first (ties broken by Shortest Processing Time)
;; 3. **SPT** — Shortest Processing Time first (ties broken by Earliest Due Date)

(kind/mermaid
 "flowchart TD
    A[\"Historical job dataset (8 jobs: processingtime, duedate)\"] --> B[\"Bootstrap 8 jobs with replacement (sampling processing times)\"]
    B --> C[\"Assign shuffled due dates without replacement\"]
    C --> D[\"Compute total lateness under FIFO, EDD, and SPT\"]
    D --> E{\"250 replications complete?\"}
    E -->|No| B
    E -->|Yes| F[\"Combine results into tidy dataset and compare distributions via box/violin plots\"]")

(def jobs
  (tc/dataset
   {:job            [1 2 3 4 5 6 7 8]
    :processingtime [2 3 2 1 4 3 4 2]
    :duedate        [7 3 11 5 13 10 15 17]}))

jobs

;; ## Part (a) (2 pts): Bootstrap a simulated day of jobs
;;
;; Sample 8 jobs with replacement from historical jobs (carrying their processing times),
;; and assign due dates sampled **without** replacement from historical due dates.
;;
;; **ANSWER**

(defn sample-jobs
  "Generates one bootstrapped day of jobs: samples `n` jobs with replacement
  and assigns historical due dates shuffled without replacement."
  ([job-ds]
   (sample-jobs job-ds (java.util.Random.)))
  ([job-ds ^java.util.Random rng]
   (let [rows       (vec (tc/rows job-ds :as-maps))
         n          (count rows)
         picked     (repeatedly n #(nth rows (.nextInt rng n)))
         due-dates  (vec (let [ds (java.util.ArrayList. ^java.util.Collection (map :duedate rows))]
                           (java.util.Collections/shuffle ds rng)
                           ds))]
     (tc/dataset
      (map (fn [row dd]
             {:job            (:job row)
              :processingtime (:processingtime row)
              :duedate        dd})
           picked
           due-dates)))))

(def job-sim (sample-jobs jobs (java.util.Random. 1234)))
job-sim

;; ## Part (b) (5 pts): Scheduling rules and total lateness (tardiness)
;;
;; For each job $i$ with completion time $C_i$ and due date $d_i$, tardiness is $\max(0, C_i - d_i)$.
;;
;; **ANSWER**

(defn lateness [due-date completion-date]
  (max 0 (- completion-date due-date)))

(defn total-lateness
  "Calculates total tardiness (sum of max(0, completion - duedate)) for an ordered job dataset."
  [ordered-job-ds]
  (let [rows (tc/rows ordered-job-ds :as-maps)]
    (first
     (reduce (fn [[tot-late comp-time] {:keys [processingtime duedate]}]
               (let [new-comp (+ comp-time processingtime)]
                 [(+ tot-late (lateness duedate new-comp))
                  new-comp]))
             [0 0]
             rows))))

(defn fifo-late [job-ds]
  (total-lateness job-ds))

(defn edd-late [job-ds]
  (-> job-ds
      (tc/order-by [:duedate :processingtime])
      total-lateness))

(defn spt-late [job-ds]
  (-> job-ds
      (tc/order-by [:processingtime :duedate])
      total-lateness))

;; Compare total lateness on the original schedule and on the single bootstrapped sample:

(tc/dataset
 [{:dataset "Original" :FIFO (fifo-late jobs)    :EDD (edd-late jobs)    :SPT (spt-late jobs)}
  {:dataset "Sampled"  :FIFO (fifo-late job-sim) :EDD (edd-late job-sim) :SPT (spt-late job-sim)}])

;; ## Part (c) (3 pts): 250-replication bootstrap simulation
;;
;; Simulate 250 days, evaluating FIFO, EDD, and SPT on each bootstrapped day.
;;
;; **ANSWER**

(def n-days 250)

(def sim-results-wide
  (let [rng (java.util.Random. 1234)]
    (tc/dataset
     (for [day (range 1 (inc n-days))]
       (let [sim (sample-jobs jobs rng)]
         {:day  day
          :FIFO (fifo-late sim)
          :EDD  (edd-late sim)
          :SPT  (spt-late sim)})))))

(def sim-results-long
  (tc/pivot->longer sim-results-wide [:FIFO :EDD :SPT]
                    {:target-columns :rule
                     :value-column-name :lateness}))

;; Summary statistics across the 250 replications:

(-> sim-results-long
    (tc/group-by [:rule])
    (tc/aggregate {:mean-lateness   #(stats/mean (:lateness %))
                   :median-lateness #(stats/median (:lateness %))
                   :sd-lateness     #(stats/stddev (:lateness %))
                   :max-lateness    #(apply max (:lateness %))})
    (tc/order-by [:mean-lateness]))

;; Boxplot of total lateness by scheduling rule:

(-> sim-results-long
    (plotly/base {:=x :rule
                  :=y :lateness
                  :=color :rule
                  :=title "Total Lateness by Scheduling Rule (250 Bootstrap Replications)"
                  :=x-title "Scheduling rule"
                  :=y-title "Total delay in completion (time units)"})
    (plotly/layer-boxplot))

;; Violin plot of total lateness by scheduling rule:

(-> sim-results-long
    (plotly/base {:=x :rule
                  :=y :lateness
                  :=color :rule
                  :=title "Distribution of Total Lateness by Scheduling Rule (Violin Plot)"
                  :=x-title "Scheduling rule"
                  :=y-title "Total delay in completion (time units)"})
    (plotly/layer-violin))

;; **Conclusion:** Both **EDD** and **SPT** substantially reduce total lateness compared to **FIFO**,
;; with **EDD** (Earliest Due Date) minimizing maximum lateness and yielding the lowest average
;; delay across replications (closely followed by SPT).
