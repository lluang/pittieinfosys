;; # Homework 3: S-I-R Epidemic Simulation
;;
;; *IE 0015 Information Systems — Clojure (Noj & Clay) version of `hmwk3_SIRSimulationAnswers.Rmd`*

(ns hmwk3-sir-simulation-answers
  {:clay {:quarto {:title "Homework 3: S-I-R Simulation"
                   :author "IE 0015 Information Systems"
                   :date "April 15, 2020"}}}
  (:require [tablecloth.api :as tc]
            [scicloj.tableplot.v1.plotly :as plotly]))

;; The Susceptible–Infected–Removed (S-I-R) compartmental model tracks an epidemic over time:
;;
;; $$dS = -\beta S I, \qquad dI = \beta S I - \nu I, \qquad dR = \nu I$$
;;
;; We simulate a stochastic mixing model for a population of 1,000 individuals over 365 days.

(def n-periods 365)
(def population 1000)
(def average-contacts 15)
(def p-infect 0.02)
(def recovery-rate (/ 1.0 14.0))

;; ## Question 1 (5 pts): Probability that two individuals meet (`p-contact`)
;;
;; **ANSWER**

(def p-contact (/ (double average-contacts) (double population)))
p-contact

;; ## Question 2 (10 pts): `check-infection` function
;;
;; For each susceptible individual, check each infected individual independently for
;; both contact (`rand < p-contact`) and transmission (`rand < p-infect`).
;; A susceptible individual can be infected at most once per day.
;;
;; **ANSWER**

(defn check-infection
  "Stochastically determines the number of newly infected individuals in one day
  given `n-s` susceptible, `n-i` infected, `p-c` contact probability, and `p-inf` transmission probability."
  ([n-s n-i]
   (check-infection n-s n-i p-contact p-infect))
  ([n-s n-i p-c p-inf]
   (if (and (pos? n-s) (pos? n-i))
     (loop [s 0
            newly-infected 0]
       (if (= s n-s)
         newly-infected
         (let [got-infected?
               (loop [i 0]
                 (cond
                   (= i n-i) false
                   (and (< (rand) p-c) (< (rand) p-inf)) true
                   :else (recur (inc i))))]
           (recur (inc s) (if got-infected? (inc newly-infected) newly-infected)))))
     0)))

;; Test on Day 1 (`S0 = 999`, `I0 = 1`, `R0 = 0`):

(let [s0 (dec population)
      i0 1
      di (check-infection s0 i0)]
  {:dI di :I1 (+ i0 di) :S1 (- s0 di)})

;; ## Question 3 (15 pts): `check-recover` function
;;
;; Independently test each infected individual for recovery with probability `recovery-rate`.
;;
;; **ANSWER**

(defn check-recover
  "Stochastically determines the number of infected individuals who recover in one day."
  ([n-i]
   (check-recover n-i recovery-rate))
  ([n-i rec-rate]
   (loop [i 0
          recovered 0]
     (if (= i n-i)
       recovered
       (recur (inc i)
              (if (< (rand) rec-rate) (inc recovered) recovered))))))

;; Test with 100 infected individuals:

{:recovered-out-of-100 (check-recover 100)}

;; ## Question 4 (10 pts): Simulate one year (365 days) and plot S, I, R
;;
;; **ANSWER**

(defn one-day-epidemic [n-s n-i n-r p-c p-inf rec-rate]
  (let [di (check-infection n-s n-i p-c p-inf)
        dr (check-recover n-i rec-rate)]
    [(- n-s di)
     (+ n-i di (- dr))
     (+ n-r dr)]))

(defn one-year-epidemic
  ([s0 i0 r0]
   (one-year-epidemic s0 i0 r0 p-contact p-infect recovery-rate))
  ([s0 i0 r0 p-c p-inf rec-rate]
   (loop [day 1
          s   s0
          i   i0
          r   r0
          acc [{:day 1 :S s0 :I i0 :R r0}]]
     (if (= day n-periods)
       (tc/dataset acc)
       (let [[s1 i1 r1] (one-day-epidemic s i r p-c p-inf rec-rate)]
         (recur (inc day) s1 i1 r1 (conj acc {:day (inc day) :S s1 :I i1 :R r1})))))))

(def one-year-results (one-year-epidemic 999 1 0))

;; Plot Susceptible (green), Infected (red), and Removed (blue) over 365 days:

(-> one-year-results
    (plotly/base {:=x :day
                  :=title "Single-Year Stochastic S-I-R Simulation (avg contacts = 15)"
                  :=x-title "Day"
                  :=y-title "Individuals"})
    (plotly/layer-line {:=y :S :=mark-color "green" :=name "Susceptible"})
    (plotly/layer-line {:=y :I :=mark-color "red" :=name "Infected"})
    (plotly/layer-line {:=y :R :=mark-color "blue" :=name "Removed"}))

;; Summary statistics (peak infected and duration with I >= 20):

(defn epidemic-stats [sim-ds]
  (let [above-20 (tc/select-rows sim-ds #(>= (:I %) 20))]
    (if (pos? (tc/row-count above-20))
      (let [days (:day above-20)
            infs (:I above-20)]
        {:peak      (apply max infs)
         :start-day (apply min days)
         :end-day   (apply max days)
         :duration  (- (apply max days) (apply min days))})
      {:peak      (apply max (:I sim-ds))
       :start-day nil
       :end-day   nil
       :duration  0})))

(epidemic-stats one-year-results)

;; ## Question 5 (10 pts): 100 replications — average contacts = 15 vs. 10
;;
;; **ANSWER**

(defn run-replications [n-reps avg-contacts]
  (let [pc (/ (double avg-contacts) (double population))]
    (tc/dataset
     (for [rep-id (range 1 (inc n-reps))]
       (assoc (epidemic-stats (one-year-epidemic 999 1 0 pc p-infect recovery-rate))
              :replication rep-id
              :avg-contacts avg-contacts)))))

;; 5(a) 100 replications with `average-contacts = 15`:

(def results-15 (run-replications 100 15))

(-> results-15
    (plotly/base {:=x :peak
                  :=y :duration
                  :=title "Epidemic Peak and Duration for 100 Simulations (avg contacts = 15)"
                  :=x-title "Peak Infected"
                  :=y-title "Duration with I >= 20 (days)"})
    (plotly/layer-point))

;; 5(b) 100 replications with `average-contacts = 10` (social distancing):

(def results-10 (run-replications 100 10))

(-> results-10
    (plotly/base {:=x :peak
                  :=y :duration
                  :=title "Epidemic Peak and Duration for 100 Simulations (avg contacts = 10)"
                  :=x-title "Peak Infected"
                  :=y-title "Duration with I >= 20 (days)"})
    (plotly/layer-point))

;; **Postscript:** Reducing `average-contacts` from 15 to 10 (e.g., social distancing)
;; flattens the epidemic curve: peak infections drop substantially while epidemic duration
;; tends to increase (or outbreaks die out before reaching 20 infected).
