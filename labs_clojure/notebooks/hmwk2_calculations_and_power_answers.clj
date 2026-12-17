;; # Homework 2: Calculations and Power (CrossFit Open)
;;
;; *IE 0015 — Clojure (Noj & Clay) version of `hmwk2_CalculationsAndPowerAnswers.Rmd`*

(ns hmwk2-calculations-and-power-answers
  {:clay {:quarto {:title "Homework 2: Calculations and Power"
                   :author "IE 0015"
                   :date "February 13, 2020"}}}
  (:require [clojure.string :as str]
            [tablecloth.api :as tc]
            [scicloj.tableplot.v1.plotly :as plotly]
            [scicloj.kindly.v4.kind :as kind]))

;; ## Question 1: Helper to convert score strings (`"0 days HH:MM:SS"` or `"MM:SS"`) to seconds

(defn text->seconds
  "Converts a CrossFit score string (e.g. \"0 days 00:12:34\", \"12:34\", or numeric string)
  into seconds (or numeric reps if integer)."
  [s]
  (when (and (some? s) (not= "" (str s)))
    (let [txt (str/trim (str s))]
      (cond
        (re-matches #"\d+(\.\d+)?" txt)
        (Double/parseDouble txt)

        (re-find #"(\d+):(\d+):(\d+)" txt)
        (let [[_ h m sec] (re-find #"(\d+):(\d+):(\d+)" txt)]
          (+ (* 3600.0 (Double/parseDouble h))
             (* 60.0 (Double/parseDouble m))
             (Double/parseDouble sec)))

        (re-find #"(\d+):(\d+)" txt)
        (let [[_ m sec] (re-find #"(\d+):(\d+)" txt)]
          (+ (* 60.0 (Double/parseDouble m))
             (Double/parseDouble sec)))

        :else nil))))

{:example-hms (text->seconds "0 days 00:08:45")
 :example-ms  (text->seconds "12:30")
 :example-num (text->seconds "180")}

;; ## Question 2 (1 pt): Anthropometric Measurements (converted from cm to feet, weight in lbs)

(def measurements
  {:ground-to-waist    (/ 99.0 2.54 12.0)
   :ground-to-knee     (/ 50.0 2.54 12.0)
   :knee-to-waist      (/ 49.0 2.54 12.0)
   :ground-to-shoulder (/ 149.0 2.54 12.0)
   :hand-to-shoulder   (/ 62.0 2.54 12.0)
   :chest-to-hand      (/ 76.0 2.54 12.0)
   :ground-to-hand     (/ 204.0 2.54 12.0)
   :elbow-to-shoulder  (/ 31.0 2.54 12.0)
   :waist-to-hand      (/ 105.0 2.54 12.0)
   :bodyweight         160.0})

measurements

;; ## Question 3 (2 pts): Average Power Functions (ft-lbs / sec)
;;
;; General average power formula:
;; $$\text{Power} = \frac{\text{weight} \times \text{distance} \times \text{reps/round} \times \text{rounds}}{\text{time}}$$
;;
;; ### 3(a) Average Power Flowchart

(kind/mermaid
 "flowchart TD
    A[\"Inputs: weight, distance, reps-per-round, rounds, time\"] --> B[\"Multiply weight * distance -> work per rep (ft-lbs)\"]
    B --> C[\"Multiply work per rep * reps-per-round -> work per round\"]
    C --> D[\"Multiply work per round * rounds -> total work (ft-lbs)\"]
    D --> E[\"Divide total work / time (sec) -> average power (ft-lbs/sec)\"]
    E --> F[\"Return average power\"]")

(defn avg-power [weight distance reps-per-round rounds time-sec]
  (/ (* (double weight) distance reps-per-round rounds)
     (double time-sec)))

;; ### 2017 CrossFit Open Workout Power Functions

(defn open-17-1
  [{:keys [ground-to-hand ground-to-waist bodyweight]} box-height weight time-sec]
  (let [db-snatch-work (* (+ 10 20 30 40 50) weight ground-to-hand)
        burpee-work    (* 15 5 bodyweight (+ ground-to-waist box-height))]
    (/ (+ db-snatch-work burpee-work) (double time-sec))))

(defn open-17-2
  [{:keys [knee-to-waist ground-to-waist ground-to-shoulder hand-to-shoulder bodyweight]} weight time-sec]
  (let [lunge-work     (* (+ weight bodyweight) knee-to-waist (/ (* 50.0 12.0) ground-to-waist) 2 2)
        t2b-work       (* (/ bodyweight 2.0) knee-to-waist 16 2)
        clean-work     (* weight ground-to-shoulder 8 2 2)
        muscle-up-work (* bodyweight (* 2.0 hand-to-shoulder) 16 2)]
    (/ (+ lunge-work t2b-work clean-work muscle-up-work) (double time-sec))))

(defn open-17-3
  [{:keys [knee-to-waist hand-to-shoulder ground-to-hand bodyweight]} time-sec]
  (let [c2b-work    (* bodyweight hand-to-shoulder 2 (+ 6 7 8 9 10 11) 3)
        snatch-work (+ (* bodyweight knee-to-waist)
                       (* ground-to-hand
                          (+ (* 6 95) (* 5 135) (* 4 185) (* 3 225) (* 2 245) (* 1 265))
                          3))]
    (/ (+ c2b-work snatch-work) (double time-sec))))

(defn open-17-4
  [{:keys [knee-to-waist elbow-to-shoulder bodyweight]} target-height weight time-sec]
  (let [deadlift-work (* (+ bodyweight weight) knee-to-waist 55)
        wallball-work (* (+ (* bodyweight knee-to-waist) (* 20 target-height)) 55)
        row-work      (* 55 3085.96) ;; 1 cal = 3085.96 ft-lbs
        hspu-work     (* bodyweight elbow-to-shoulder 55)]
    (/ (+ deadlift-work wallball-work row-work hspu-work) (double time-sec))))

(defn open-17-5
  [{:keys [knee-to-waist hand-to-shoulder bodyweight]} weight time-sec]
  (let [thruster-work (* (+ (* bodyweight knee-to-waist)
                            (* weight (+ knee-to-waist hand-to-shoulder)))
                         9 10)]
    (/ thruster-work (double time-sec))))

;; ### 2018 CrossFit Open Workout Power Functions

(defn open-18-1
  [{:keys [knee-to-waist hand-to-shoulder bodyweight]} weight time-sec]
  (let [hcj-work (* weight (* 2.0 hand-to-shoulder) 10)
        t2b-work (* (/ bodyweight 2.0) knee-to-waist 8)
        row-work (* 14 3085.96)]
    (/ (+ hcj-work t2b-work row-work) (double time-sec))))

(defn open-18-2
  [{:keys [knee-to-waist ground-to-waist bodyweight]} weight time-sec]
  (let [squat-work  (* (+ weight bodyweight) knee-to-waist 55)
        burpee-work (* bodyweight ground-to-waist 55)]
    (/ (+ squat-work burpee-work) (double time-sec))))

(defn open-18-3
  [{:keys [knee-to-waist hand-to-shoulder ground-to-hand bodyweight]} ohs-weight db-weight time-sec]
  (let [ohs-work       (* (+ (* bodyweight knee-to-waist)
                             (* ohs-weight (+ knee-to-waist hand-to-shoulder)))
                          20)
        ring-mu-work   (* bodyweight (* 2.0 hand-to-shoulder) 12)
        db-snatch-work (* db-weight ground-to-hand 20)
        bar-mu-work    (* bodyweight (* 2.0 hand-to-shoulder) 12)]
    (/ (+ ohs-work ring-mu-work db-snatch-work bar-mu-work) (double time-sec))))

(defn open-18-4
  [{:keys [knee-to-waist elbow-to-shoulder bodyweight]} weight1 weight2 time-sec]
  (let [dl-work   (+ (* (+ bodyweight weight1) knee-to-waist 45)
                     (* (+ bodyweight weight2) knee-to-waist 45))
        hspu-work (* bodyweight (* 2.0 elbow-to-shoulder) 45)]
    (/ (+ dl-work hspu-work) (double time-sec))))

(defn open-18-5
  [{:keys [knee-to-waist hand-to-shoulder chest-to-hand bodyweight]} weight time-sec]
  (let [thruster-work (* (+ (* (+ bodyweight weight) knee-to-waist)
                            (* weight hand-to-shoulder))
                         63)
        c2b-work      (* bodyweight chest-to-hand 63)]
    (/ (+ thruster-work c2b-work) (double time-sec))))

;; ## Question 4 (5 pts): Calculate and plot average power & rank distributions for an affiliate
;;
;; Using `../data/2019_opens_athletes.csv` and `../data/2019_opens_scores.csv` for a sample affiliate.

(def athletes-2019
  (-> (tc/dataset "../data/2019_opens_athletes.csv"
                  {:key-fn keyword
                   :parser-fn {"competitorid" :string}})
      (tc/select-rows #(and (= "Men" (:division %))
                            (= "Windy City CrossFit" (:affiliatename %))))))

(def windy-ids (set (:competitorid athletes-2019)))

(def windy-scores
  (-> (tc/dataset "../data/2019_opens_scores.csv"
                  {:key-fn keyword
                   :parser-fn {"competitorid" :string}})
      (tc/select-rows #(and (windy-ids (:competitorid %))
                            (number? (:time %))
                            (pos? (:time %))))
      (tc/map-columns :workout [:ordinal] #(str "19." %))
      (tc/map-columns :est-power [:ordinal :time]
                      (fn [ord t]
                        (case (long ord)
                          1 (open-18-1 measurements 50 t)
                          2 (open-18-2 measurements 100 t)
                          3 (open-18-3 measurements 115 50 t)
                          4 (open-18-4 measurements 155 205 t)
                          5 (open-18-5 measurements 95 t)
                          nil)))))

;; Boxplot of estimated average power by workout:

(-> windy-scores
    (tc/select-rows #(number? (:est-power %)))
    (plotly/base {:=x :workout
                  :=y :est-power
                  :=title "Distribution of Estimated Average Power by Workout (Windy City CrossFit)"
                  :=x-title "Workout"
                  :=y-title "ft-lbs / sec"})
    (plotly/layer-boxplot))

;; Boxplot of workout rank by workout:

(-> windy-scores
    (tc/select-rows #(number? (:rank %)))
    (plotly/base {:=x :workout
                  :=y :rank
                  :=title "Distribution of Rank by Workout (Windy City CrossFit)"
                  :=x-title "Workout"
                  :=y-title "Rank"})
    (plotly/layer-boxplot))
