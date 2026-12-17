;; # Lab 10: Transforms and Modeling
;;
;; *IE 0015 Information Systems — Clojure (Noj & Clay) version of `lab10TransformsModelingAnswers.Rmd`*

(ns lab10-transforms-modeling-answers
  {:clay {:quarto {:title "Lab 10: Transforms and Modeling"
                   :author "IE 0015 Information Systems"
                   :date "March 2017"}}}
  (:require [tablecloth.api :as tc]
            [tech.v3.datatype.functional :as dfn]
            [fastmath.stats :as stats]
            [fastmath.ml.regression :as reg]
            [scicloj.tableplot.v1.plotly :as plotly]
            [scicloj.kindly.v4.kind :as kind]))

;; Load the ACS Personal Record dataset (`../data/ss12ppaPittsburgh01701.csv`).

(def ss12ppa-raw
  (tc/dataset "../data/ss12ppaPittsburgh01701.csv"
              {:key-fn keyword
               :parser-fn {"SCHL" :string
                           "PINCP" :string}}))

;; ## Question 1 (2 pts): Recode Educational Attainment (`SCHL`) and Citizenship (`CIT`)
;;
;; **ANSWER**

(def education-map
  {"bb" 0 "01" 0 "02" 0 "03" 0
   "04" 1 "05" 2 "06" 3 "07" 4 "08" 5 "09" 6
   "10" 7 "11" 8 "12" 9 "13" 10 "14" 11 "15" 12
   "16" 12 "17" 12 "18" 12 "19" 13 "20" 14
   "21" 16 "22" 18 "23" 19 "24" 21
   "1" 0 "2" 0 "3" 0 "4" 1 "5" 2 "6" 3 "7" 4 "8" 5 "9" 6})

(def citizenship-map
  {1 "Born in the U.S."
   2 "Born in Puerto Rico, Guam, U.S.V.I., or the N. Marianas"
   3 "Born abroad of American parent(s)"
   4 "U.S. citizen by naturalization"
   5 "Not a citizen of the U.S."})

(defn parse-pincp [v]
  (when (and (some? v) (not= v "bbbbbb") (not= v ""))
    (try (Double/parseDouble (str v)) (catch Exception _ nil))))

(def ss12ppa-recoded
  (-> ss12ppa-raw
      (tc/map-columns :attainment [:SCHL] #(get education-map (str %)))
      (tc/map-columns :citizenship [:CIT] #(get citizenship-map %))
      (tc/map-columns :pincp-num [:PINCP] parse-pincp)))

;; ## Question 2 (4 pts): Filter positive income (`PINCP > 0`) and apply variable transforms
;;
;; - `lPINCP`: $\ln(\text{PINCP})$
;; - `age01`: min-max rescaling of `AGEP` to $[0, 1]$
;; - `zSCHL`: Z-score of educational `attainment`
;;
;; **ANSWER**

(kind/mermaid
 "flowchart TD
    A[\"Start with recoded ss12ppa dataset\"] --> B[\"Filter rows with valid numeric PINCP > 0 and non-nil AGEP, attainment, citizenship, COW\"]
    B --> C[\"Compute lPINCP = ln(PINCP)\"]
    B --> D[\"Compute age01 = (AGEP - min) / (max - min)\"]
    B --> E[\"Compute zSCHL = (attainment - mean) / sd\"]
    C --> F[\"Add transformed columns to ss12ppa\"]
    D --> F
    E --> F
    F --> G[\"Plot histograms of lPINCP, age01, and zSCHL\"]")

(defn rescale-01 [xs]
  (let [mn (dfn/reduce-min xs)
        mx (dfn/reduce-max xs)
        rng (- mx mn)]
    (mapv #(/ (- (double %) mn) rng) xs)))

(defn z-score [xs]
  (let [mu (stats/mean xs)
        sd (stats/stddev xs)]
    (mapv #(/ (- (double %) mu) sd) xs)))

(def ss12ppa
  (let [filtered (tc/select-rows ss12ppa-recoded
                                 (fn [row]
                                   (and (number? (:pincp-num row))
                                        (pos? (:pincp-num row))
                                        (number? (:attainment row))
                                        (number? (:AGEP row))
                                        (some? (:citizenship row))
                                        (some? (:COW row)))))]
    (-> filtered
        (tc/map-columns :lPINCP [:pincp-num] #(Math/log (double %)))
        (tc/add-column :age01 (rescale-01 (:AGEP filtered)))
        (tc/add-column :zSCHL (z-score (:attainment filtered)))
        (tc/map-columns :RAC1P-str [:RAC1P] str)
        (tc/map-columns :SEX-str [:SEX] str)
        (tc/map-columns :COW-str [:COW] str))))

;; Histograms of the three transformed variables:

(-> ss12ppa
    (plotly/base {:=x :lPINCP
                  :=title "Histogram of Log Personal Income"
                  :=x-title "Log of income"})
    (plotly/layer-histogram))

(-> ss12ppa
    (plotly/base {:=x :age01
                  :=title "Histogram of Rescaled Age (0-1)"
                  :=x-title "Rescaled age"})
    (plotly/layer-histogram))

(-> ss12ppa
    (plotly/base {:=x :zSCHL
                  :=title "Histogram of Educational Attainment Z-Score"
                  :=x-title "Z score of educational attainment"})
    (plotly/layer-histogram))

;; ## Question 3 (4 pts): Linear regression model for personal income & isolating citizenship
;;
;; Model: `PINCP ~ citizenship + RAC1P + SEX + COW + age01 + attainment`
;;
;; **ANSWER**

(def num-cols [:age01 :attainment])
(def cat-cols [:citizenship :RAC1P-str :SEX-str :COW-str])

(defn encode-row [row cat-levels]
  (vec (concat
        (for [c num-cols] (double (get row c)))
        (for [c cat-cols
              lvl (get cat-levels c)]
          (if (= (get row c) lvl) 1.0 0.0)))))

(def income-model
  (let [rows       (vec (tc/rows ss12ppa :as-maps))
        cat-levels (into {}
                         (for [c cat-cols]
                           [c (vec (rest (sort (distinct (map c rows)))))]))
        col-names  (vec (concat (map name num-cols)
                                (for [c cat-cols
                                      lvl (get cat-levels c)]
                                  (str (name c) "=" lvl))))
        xss        (mapv #(encode-row % cat-levels) rows)
        ys         (mapv double (:pincp-num ss12ppa))
        model      (reg/lm ys xss {:names col-names})]
    {:model      model
     :col-names  (mapv str (:names model))
     :coeffs     (:coefficients model)
     :r-squared  (:r-squared model)
     :adj-r2     (:adjusted-r-squared model)
     :cat-levels cat-levels}))

(tc/dataset
 (map (fn [term {:keys [estimate stderr t-value p-value]}]
        {:term      term
         :estimate  estimate
         :std-error stderr
         :t-value   t-value
         :p-value   p-value})
      (:col-names income-model)
      (:coeffs income-model)))

;; ### 3(b) Data grid isolating the effect of `citizenship`
;;
;; Hold all other predictors at their typical values (median for numeric, mode for categorical)
;; and predict `PINCP` across each `citizenship` category.

(defn mode-val [xs]
  (key (apply max-key val (frequencies xs))))

(let [typical-age01 (stats/median (:age01 ss12ppa))
      typical-att   (stats/median (:attainment ss12ppa))
      typical-rac   (mode-val (:RAC1P-str ss12ppa))
      typical-sex   (mode-val (:SEX-str ss12ppa))
      typical-cow   (mode-val (:COW-str ss12ppa))
      {:keys [model cat-levels]} income-model
      cits          (sort (distinct (:citizenship ss12ppa)))]
  (tc/dataset
   (for [cit cits]
     (let [row  {:age01 typical-age01
                 :attainment typical-att
                 :citizenship cit
                 :RAC1P-str typical-rac
                 :SEX-str typical-sex
                 :COW-str typical-cow}
           pred (model (encode-row row cat-levels))]
       {:citizenship cit
        :predicted-income pred}))))

;; **3(c) Discussion:** After controlling for age, education, race, sex, and class of worker,
;; naturalized U.S. citizens often show higher predicted incomes than other groups, and
;; citizenship differences are substantially smaller (and often not statistically significant)
;; once other socioeconomic factors are accounted for.
