;; # Lab 10: Probability and Simulation
;;
;; *IE 0015 Information Systems — Clojure (Noj & Clay) version of `Lab10ProbabilityAnswers.Rmd`*

(ns lab10-probability-answers
  {:clay {:quarto {:title "Lab 10: Probability and Simulation"
                   :author "IE 0015 Information Systems"
                   :date "April 2-3, 2020"}}}
  (:require [tablecloth.api :as tc]
            [tech.v3.datatype.functional :as dfn]
            [fastmath.stats :as stats]
            [fastmath.random :as r]
            [scicloj.tableplot.v1.plotly :as plotly])
  (:import [org.apache.commons.math3.distribution NormalDistribution]
           [org.apache.commons.math3.stat.inference KolmogorovSmirnovTest]))

;; ## Part 1: Bookstore (5 points)
;;
;; A bookstore offers a chemistry textbook for $159 and a supplement for $41.
;; - 25% of students buy only the textbook ($159)
;; - 60% buy both textbook and supplement ($200)
;; - 15% buy neither ($0)
;;
;; ### 1(a) Probability and revenue table

(def bookstore-table
  (tc/dataset
   {:event       ["text" "text + suppl" "none"]
    :probability [0.25 0.60 0.15]
    :revenue     [159 200 0]}))

bookstore-table

;; Expected revenue per student:

(dfn/sum (dfn/* (:probability bookstore-table) (:revenue bookstore-table)))

;; ### 1(b) Function to simulate revenue for a single class

(defn class-revenue
  "Simulates total bookstore revenue for a class of `n-students`."
  [n-students]
  (reduce
   (fn [acc _]
     (let [p (rand)]
       (+ acc (cond
                (< p 0.25) 159
                (< p 0.85) 200
                :else      0))))
   0
   (range n-students)))

;; ### 1(c) Simulate 10,000 classes of 20 students

(def n-students 20)
(def n-classes 10000)

(def chem-classes
  (vec (repeatedly n-classes #(class-revenue n-students))))

(def mean-chem (stats/mean chem-classes))
(def sd-chem   (stats/stddev chem-classes))

(defn pct-within-sd [xs mu sd k]
  (let [lo (- mu (* k sd))
        hi (+ mu (* k sd))]
    (/ (double (count (filter #(<= lo % hi) xs)))
       (count xs))))

{:mean       mean-chem
 :sd         sd-chem
 :within-1sd (pct-within-sd chem-classes mean-chem sd-chem 1)
 :within-2sd (pct-within-sd chem-classes mean-chem sd-chem 2)
 :within-3sd (pct-within-sd chem-classes mean-chem sd-chem 3)}

;; Histogram of simulated class revenues:

(-> (tc/dataset {:class-revenue chem-classes})
    (plotly/base {:=x :class-revenue
                  :=title "Simulated Chemistry Class Revenue (10,000 classes of 20)"
                  :=x-title "Class Revenue ($)"
                  :=y-title "Results out of 10,000 samples"})
    (plotly/layer-histogram))

;; ### 1(d) Discussion
;;
;; Compare against the empirical rule (68–95–99.7%) for a Normal / t-distribution.
;; Notice that the simulated distribution is slightly left-skewed rather than perfectly symmetric.

;; ## Part 2: NBA Player Heights
;;
;; Does the height of NBA players fit a normal distribution?
;; Load the OpenIntro `nba_heights` dataset (inches column `h_in`).

(def nba-heights
  (tc/dataset "https://www.openintro.org/data/csv/nba_heights.csv" {:key-fn keyword}))

(def heights (vec (remove nil? (:h_in nba-heights))))

;; ### 2(a) Summary statistics (mean, sd, skewness, kurtosis) & Normal fit

(def h-mean (stats/mean heights))
(def h-sd   (stats/stddev heights))

{:n        (count heights)
 :mean     h-mean
 :sd       h-sd
 :skewness (stats/skewness heights)
 :kurtosis (stats/kurtosis heights)}

;; Kolmogorov–Smirnov goodness-of-fit test against Normal(mean, sd):

(let [ks-test (KolmogorovSmirnovTest.)
      norm-d  (NormalDistribution. h-mean h-sd)
      arr     (double-array heights)]
  {:ks-statistic (.kolmogorovSmirnovStatistic ks-test norm-d arr)
   :ks-p-value   (.kolmogorovSmirnovTest ks-test norm-d arr)})

;; Histogram of NBA player heights:

(-> (tc/dataset {:height-in heights})
    (plotly/base {:=x :height-in
                  :=title "Distribution of NBA Player Heights (inches)"
                  :=x-title "Height (inches)"
                  :=y-title "Count"})
    (plotly/layer-histogram))

;; Normal Q–Q plot:

(let [sorted-h (vec (sort heights))
      n        (count sorted-h)
      norm-d   (r/distribution :normal {:mu h-mean :sd h-sd})
      theo-q   (mapv #(r/icdf norm-d (/ (+ % 0.5) n)) (range n))]
  (-> (tc/dataset {:theoretical theo-q
                   :sample sorted-h})
      (plotly/base {:=x :theoretical
                    :=y :sample
                    :=title "Normal Q-Q Plot of NBA Player Heights"
                    :=x-title "Theoretical Normal Quantiles (in)"
                    :=y-title "Sample Quantiles (in)"})
      (plotly/layer-point)
      (plotly/layer-line {:=x :theoretical :=y :theoretical :=mark-color "red" :=name "45-deg line"})))

;; ### 2(b) Discussion
;;
;; The Q-Q plot generally follows the reference line and summary skewness/kurtosis are
;; close to Normal, though players are selected by position (guard, forward, center),
;; so heights reflect a mixture of position-specific distributions rather than a single
;; independent Normal sample.
