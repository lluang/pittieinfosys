;; # Lab 4: Simple Graphs with Tableplot (Plotly)
;;
;; *IE 0015 Information Systems — Clojure (Noj & Clay) version of `lab4SimpleGraphsAnswers.Rmd`*

(ns lab4-simple-graphs-answers
  {:clay {:quarto {:title "Lab 4: Simple Graphs"
                   :author "IE 0015 Information Systems"
                   :date "January 30/31, 2020"}}}
  (:require [tablecloth.api :as tc]
            [scicloj.tableplot.v1.plotly :as plotly]))

;; Load the NSFG Female Pregnancy dataset.

(def fem-preg
  (tc/dataset "../data/nsfgFemPreg.csv" {:key-fn keyword}))

;; ## Question 1 (4 pts): Pregnancy length histograms by outcome
;;
;; Plot three histograms of `PRGLNGTH` (duration of pregnancy in weeks):
;; 1. All live births (`OUTCOME == 1`)
;; 2. Current pregnancy (`OUTCOME == 6`)
;; 3. Miscarriages (`OUTCOME == 4`)
;;
;; **ANSWER**

(-> fem-preg
    (tc/select-rows #(= 1 (:OUTCOME %)))
    (plotly/base {:=x :PRGLNGTH
                  :=title "Pregnancy length - Live births"
                  :=x-title "Pregnancy length (weeks)"
                  :=y-title "Number of live births"})
    (plotly/layer-histogram))

(-> fem-preg
    (tc/select-rows #(= 6 (:OUTCOME %)))
    (plotly/base {:=x :PRGLNGTH
                  :=title "Current pregnancy"
                  :=x-title "Pregnancy length (weeks)"
                  :=y-title "Count"})
    (plotly/layer-histogram))

(-> fem-preg
    (tc/select-rows #(= 4 (:OUTCOME %)))
    (plotly/base {:=x :PRGLNGTH
                  :=title "Miscarriages"
                  :=x-title "Pregnancy length (weeks)"
                  :=y-title "Count"})
    (plotly/layer-histogram))

;; **Interpretation:** Based on the miscarriage histogram, miscarriages tend to occur
;; within the first 20 weeks of pregnancy.

;; ## Question 2 (6 pts): Birth weight and birth order
;;
;; `BIRTHWGT_LB1` is the birth weight in pounds of the first child of a pregnancy,
;; and `pregordr` indicates pregnancy order.
;;
;; Filter out missing values and sentinel codes (`BIRTHWGT_LB1 >= 98` / `99`).
;;
;; **ANSWER**

(def birthweight-data
  (-> fem-preg
      (tc/select-rows (fn [row]
                        (let [w (:BIRTHWGT_LB1 row)]
                          (and (number? w) (< w 99)))))
      (tc/map-columns :pregordr-str [:pregordr] str)))

;; ### 2(b) Boxplot of birth weight by pregnancy order

(-> birthweight-data
    (plotly/base {:=x :pregordr-str
                  :=y :BIRTHWGT_LB1
                  :=title "Birthweight by pregnancy order"
                  :=x-title "Pregnancy order"
                  :=y-title "Birthweight (lbs)"})
    (plotly/layer-boxplot))

;; ### 2(c) Jittered scatter plot of birth weight by pregnancy order

(def birthweight-jittered
  (tc/add-column birthweight-data
                 :pregordr-jitter
                 (map (fn [p] (+ (double p) (- (rand 0.4) 0.2)))
                      (:pregordr birthweight-data))))

(-> birthweight-jittered
    (plotly/base {:=x :pregordr-jitter
                  :=y :BIRTHWGT_LB1
                  :=title "Birthweight by pregnancy order - jitter plot"
                  :=x-title "Pregnancy order"
                  :=y-title "Birthweight (lbs)"})
    (plotly/layer-point))

;; ### 2(d) Jitter plot with low opacity (`alpha = 1/20`)

(-> birthweight-jittered
    (plotly/base {:=x :pregordr-jitter
                  :=y :BIRTHWGT_LB1
                  :=title "Birthweight by pregnancy order - jitter plot with alpha"
                  :=x-title "Pregnancy order"
                  :=y-title "Birthweight (lbs)"})
    (plotly/layer-point {:=mark-opacity 0.05}))

;; ### 2(e)-(f) Discussion
;;
;; There are many missing values in `BIRTHWGT_LB1` because pregnancies that do not result
;; in live births (such as miscarriages or ongoing pregnancies) do not have a recorded birth weight.
