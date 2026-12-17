;; # Lab 6: Complex Graphs
;;
;; *IE 0015 Information Systems — Clojure (Noj & Clay) version of `Lab6ComplexGraphsAnswer.Rmd`*

(ns lab6-complex-graphs-answer
  {:clay {:quarto {:title "Lab 6: Complex Graphs"
                   :author "IE 0015 Information Systems"
                   :date "February 2020"}}}
  (:require [tablecloth.api :as tc]
            [scicloj.tableplot.v1.plotly :as plotly]
            [scicloj.kindly.v4.kind :as kind]))

;; Load the NSFG Female Pregnancy dataset and join human-readable labels for `HISPRACE` and `HIEDUC`.

(def race-origin
  (tc/dataset
   {:HISPRACE [1 2 3 4]
    :raceorigin ["Hispanic"
                 "Non-Hispanic White"
                 "Non-Hispanic Black"
                 "Non-Hispanic Other"]}))

(def highest-education
  (tc/dataset
   {:HIEDUC [5 6 7 8 9 10 11 12 13 14 15]
    :highesteducation ["9TH GRADE OR LESS"
                       "10TH GRADE"
                       "11TH GRADE"
                       "12TH GRADE, NO DIPLOMA"
                       "HIGH SCHOOL GRADUATE OR GED"
                       "SOME COLLEGE BUT NO DEGREE"
                       "ASSOCIATE DEGREE"
                       "BACHELOR'S DEGREE"
                       "MASTER'S DEGREE"
                       "DOCTORATE DEGREE"
                       "PROFESSIONAL DEGREE"]}))

(def fem-preg
  (-> (tc/dataset "../data/nsfgFemPreg.csv" {:key-fn keyword})
      (tc/left-join race-origin :HISPRACE)
      (tc/left-join highest-education :HIEDUC)
      (tc/select-rows (fn [row]
                        (let [lb (:BIRTHWGT_LB1 row)]
                          (and (number? lb) (< lb 98)))))
      (tc/map-columns :birthweight [:BIRTHWGT_LB1 :BIRTHWGT_OZ1]
                      (fn [lb oz]
                        (+ (double lb)
                           (if (and (number? oz) (< oz 98))
                             (/ (double oz) 16.0)
                             0.0))))))

;; ## Question 1 (5 pts): Distribution of newborn birthweight separated by race
;;
;; Using multiple plot styles (overlaid/stacked histograms, grouped histograms, and boxplots)
;; to compare birthweight distributions across `raceorigin`.
;;
;; **ANSWER**

;; ### 1(a) Overlaid normalized histogram by race

(-> fem-preg
    (plotly/base {:=x :birthweight
                  :=color :raceorigin
                  :=title "Birthweight Distribution by Race (Overlaid Histogram)"
                  :=x-title "Birthweight (lbs)"})
    (plotly/layer-histogram {:=mark-opacity 0.5}))

;; ### 1(b) Boxplot of birthweight by race

(-> fem-preg
    (plotly/base {:=x :raceorigin
                  :=y :birthweight
                  :=color :raceorigin
                  :=title "Birthweight Distribution by Race (Boxplot)"
                  :=x-title "Race / Origin"
                  :=y-title "Birthweight (lbs)"})
    (plotly/layer-boxplot))

;; ### 1(c) Faceted histograms by race (Plotly subplots via Kindly)

(let [races (distinct (:raceorigin fem-preg))]
  (kind/fragment
   (for [r races]
     (-> fem-preg
         (tc/select-rows #(= r (:raceorigin %)))
         (plotly/base {:=x :birthweight
                       :=title (str "Birthweight — " r)
                       :=x-title "Birthweight (lbs)"})
         (plotly/layer-histogram)))))

;; ## Question 2 (5 pts): Breastfeeding duration by race and mother's education
;;
;; Filter valid breastfeeding weeks (`BFEEDWKS < 100`) and compare across
;; `highesteducation` and `raceorigin`.
;;
;; **ANSWER**

(def breastfeeding
  (-> fem-preg
      (tc/select-rows (fn [row]
                        (let [w (:BFEEDWKS row)]
                          (and (number? w) (< w 100)))))))

;; Count of observations by education level and race:

(-> breastfeeding
    (tc/group-by [:highesteducation :raceorigin])
    (tc/aggregate {:count tc/row-count})
    (plotly/base {:=x :highesteducation
                  :=y :count
                  :=color :raceorigin
                  :=title "Breastfeeding Respondents by Education Level and Race"
                  :=x-title "Highest education level achieved"
                  :=y-title "Count"})
    (plotly/layer-bar))

;; Boxplots of breastfeeding duration (`BFEEDWKS`) by education level, separated by race:

(let [races (distinct (:raceorigin breastfeeding))]
  (kind/fragment
   (for [r races]
     (-> breastfeeding
         (tc/select-rows #(= r (:raceorigin %)))
         (plotly/base {:=x :highesteducation
                       :=y :BFEEDWKS
                       :=title (str "Breastfeeding Duration by Education — " r)
                       :=x-title "Highest education level achieved"
                       :=y-title "Breastfeeding (weeks)"})
         (plotly/layer-boxplot)))))
