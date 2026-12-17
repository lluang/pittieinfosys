;; # Lab 10: Multiple Linear Regression
;;
;; *IE 0015 Information Systems Engineering — Clojure (Noj & Clay) version of `Lab10RegressionAnswers.Rmd`*

(ns lab10-regression-answers
  {:clay {:quarto {:title "Lab 10: Regression"
                   :author "IE 0015 Information Systems Engineering"
                   :date "March 28/29, 2019"}}}
  (:require [tablecloth.api :as tc]
            [fastmath.stats :as stats]
            [fastmath.random :as r]
            [fastmath.ml.regression :as reg]
            [scicloj.tableplot.v1.plotly :as plotly]))

;; Load the Titanic dataset and extract passenger `Title` from `Name`.

(defn extract-title [passenger-name]
  (when passenger-name
    (second (re-find #",\s+([A-Za-z ]+\.)" passenger-name))))

(def titanic-raw
  (-> (tc/dataset "../data/titanictrain.csv" {:key-fn keyword})
      (tc/map-columns :Title [:Name] extract-title)))

(distinct (:Title titanic-raw))

;; Helper for OLS multiple linear regression with categorical dummy encoding
;; using Scicloj's `fastmath.ml.regression/lm` (bundled in `org.scicloj/noj`).

(defn encode-row
  "Encodes a single map row into a numeric feature vector matching `num-cols` and `cat-levels`."
  [row num-cols cat-cols cat-levels]
  (vec (concat
        (for [c num-cols] (double (get row c)))
        (for [c cat-cols
              lvl (get cat-levels c)]
          (if (= (get row c) lvl) 1.0 0.0)))))

(defn build-design-matrix
  "Builds numeric design matrix and feature names from a dataset, given
  numeric column keys and categorical column keys (dummy-encoded, dropping first level)."
  [ds num-cols cat-cols]
  (let [rows       (vec (tc/rows ds :as-maps))
        cat-levels (into {}
                         (for [c cat-cols]
                           [c (vec (rest (sort (distinct (map c rows)))))]))
        col-names  (vec (concat (map name num-cols)
                                (for [c cat-cols
                                      lvl (get cat-levels c)]
                                  (str (name c) "=" lvl))))
        xss        (mapv #(encode-row % num-cols cat-cols cat-levels) rows)]
    {:xss xss :col-names col-names :cat-levels cat-levels}))

(defn fit-ols
  "Fits an OLS regression model `y-col ~ num-cols + cat-cols` using `fastmath.ml.regression/lm`."
  [ds y-col num-cols cat-cols]
  (let [{:keys [xss col-names cat-levels]} (build-design-matrix ds num-cols cat-cols)
        ys    (mapv double (get ds y-col))
        model (reg/lm ys xss {:names col-names})]
    {:model      model
     :col-names  (mapv str (:names model))
     :coeffs     (:coefficients model)
     :r-squared  (:r-squared model)
     :adj-r2     (:adjusted-r-squared model)
     :rss        (:rss model)
     :tss        (:tss model)
     :f-stat     (:f-statistic model)
     :p-value    (:p-value model)
     :residuals  (vec (:raw (:residuals model)))
     :fitted     (vec (:fitted model))
     :num-cols   num-cols
     :cat-cols   cat-cols
     :cat-levels cat-levels}))

(defn ols-summary-table [{:keys [col-names coeffs]}]
  (tc/dataset
   (map (fn [term {:keys [estimate stderr t-value p-value]}]
          {:term      term
           :estimate  estimate
           :std-error stderr
           :t-value   t-value
           :p-value   p-value})
        col-names
        coeffs)))

(defn predict-ols
  "Predicts responses for new rows using a fitted `fit-ols` model."
  [{:keys [model num-cols cat-cols cat-levels]} rows]
  (mapv (fn [row]
          (model (encode-row row num-cols cat-cols cat-levels)))
        rows))

;; ## Question 1 (4 pts): Multiple linear regression `Age ~ Sex + Pclass`
;;
;; 1(a) Remove rows missing `Age`:

(def titanic
  (tc/select-rows titanic-raw #(number? (:Age %))))

;; 1(b)-(c) Fit `Age ~ Sex + Pclass` and inspect summary / fit metrics:

(def age-lm1
  (fit-ols titanic :Age [:Pclass] [:Sex]))

(ols-summary-table age-lm1)

{:r-squared (:r-squared age-lm1)
 :adj-r2    (:adj-r2 age-lm1)
 :rss       (:rss age-lm1)
 :tss       (:tss age-lm1)}

;; 1(d) Diagnostic plots: Residuals vs Fitted and Normal Q-Q plot

(def diag1-ds
  (tc/add-columns titanic
                  {:fitted    (:fitted age-lm1)
                   :residuals (:residuals age-lm1)}))

(-> diag1-ds
    (plotly/base {:=x :fitted
                  :=y :residuals
                  :=title "Model 1: Residuals vs Fitted"
                  :=x-title "Fitted Age"
                  :=y-title "Residuals"})
    (plotly/layer-point))

(let [res    (vec (sort (:residuals age-lm1)))
      n      (count res)
      norm-d (r/distribution :normal {:mu 0.0 :sd (stats/stddev res)})
      theo   (mapv #(r/icdf norm-d (/ (+ % 0.5) n)) (range n))]
  (-> (tc/dataset {:theoretical theo :residuals res})
      (plotly/base {:=x :theoretical
                    :=y :residuals
                    :=title "Model 1: Normal Q-Q Plot of Residuals"
                    :=x-title "Theoretical Quantiles"
                    :=y-title "Residuals"})
      (plotly/layer-point)))

;; ## Question 2 (4 pts): Adding `Title` vs `Fare` to the model
;;
;; 2(a) Plot Model 1 residuals against `Title` and against `Fare`:

(-> diag1-ds
    (plotly/base {:=x :Title
                  :=y :residuals
                  :=title "Age prediction errors by social title"
                  :=x-title "Title"
                  :=y-title "Residuals on age prediction"})
    (plotly/layer-boxplot))

(-> diag1-ds
    (plotly/base {:=x :Fare
                  :=y :residuals
                  :=title "Age prediction errors by fare"
                  :=x-title "Fare"
                  :=y-title "Residuals on age prediction"})
    (plotly/layer-point))

;; Residuals vary strongly by `Title` (e.g., `Master.` vs `Mr.`/`Mrs.`), whereas
;; residuals across `Fare` are relatively uniform. Add `Title` to the model.

;; 2(b) Fit `Age ~ Sex + Pclass + Title`:

(def age-lm2
  (fit-ols titanic :Age [:Pclass] [:Sex :Title]))

(ols-summary-table age-lm2)

{:model1-adj-r2 (:adj-r2 age-lm1)
 :model2-adj-r2 (:adj-r2 age-lm2)
 :model1-rss    (:rss age-lm1)
 :model2-rss    (:rss age-lm2)}

;; Model 2 residuals by `Title`:

(-> titanic
    (tc/add-column :residuals2 (:residuals age-lm2))
    (plotly/base {:=x :Title
                  :=y :residuals2
                  :=title "Age prediction errors by social title — Model 2"
                  :=x-title "Title"
                  :=y-title "Residuals on age prediction"})
    (plotly/layer-boxplot))

;; ## Question 3 (2 pts): Predict ages for sample passengers using Model 2

(def sample-passengers
  (-> titanic
      (tc/select-rows [12 50])
      (tc/select-columns [:Pclass :Name :Sex :SibSp :Embarked :Title :Age])))

(tc/add-column sample-passengers
               :predicted-age
               (predict-ols age-lm2 (tc/rows sample-passengers :as-maps)))
