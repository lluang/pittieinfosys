;; # Lab 11: Data Cleaning (Missing Age Imputation)
;;
;; *IE 0015 Information Systems Engineering — Clojure (Noj & Clay) version of `Lab11CleaningDataAnswers.Rmd`*

(ns lab11-cleaning-data-answers
  {:clay {:quarto {:title "Lab 11: Data Cleaning"
                   :author "IE 0015 Information Systems Engineering"
                   :date "April 2016"}}}
  (:require [tablecloth.api :as tc]
            [fastmath.stats :as stats]
            [scicloj.tableplot.v1.plotly :as plotly]))

;; Load the Titanic training dataset (`../data/titanictrain.csv`).

(def titanic
  (tc/dataset "../data/titanictrain.csv" {:key-fn keyword}))

(tc/info titanic)

;; ## Question 1 (2 pts): Summary values
;;
;; i. Filter rows missing `Age` and inspect the first few rows.
;; ii. Plot the age distribution and compare mean vs median as imputation values.
;;
;; **ANSWER**

(-> titanic
    (tc/select-rows #(nil? (:Age %)))
    (tc/head 6))

(def known-ages
  (vec (remove nil? (:Age titanic))))

{:mean-age   (stats/mean known-ages)
 :median-age (stats/median known-ages)}

(-> titanic
    (tc/select-rows #(number? (:Age %)))
    (plotly/base {:=x :Age
                  :=title "Age distribution of Titanic Passengers"
                  :=x-title "Passenger age"
                  :=y-title "Number of passengers"})
    (plotly/layer-histogram {:=histogram-nbins 20}))

;; Because the age distribution is right-skewed, the median is generally preferred over
;; the mean — however, if we care specifically about identifying children (*women and children first*),
;; a single global summary value cannot distinguish children from adults.

;; ## Question 2 (4 pts): Hot Deck Imputation
;;
;; Impute missing ages by randomly sampling an observed `Age` from passengers in the
;; same passenger class (`Pclass`), storing the result in `:HotDeckAge`.
;;
;; **ANSWER**

(def ages-by-pclass
  (into {}
        (for [[pclass ds] (tc/group-by titanic [:Pclass] {:result-type :as-map})]
          [(:Pclass pclass) (vec (remove nil? (:Age ds)))])))

(defn hot-deck-age [pclass]
  (let [pool (get ages-by-pclass pclass)]
    (when (seq pool)
      (rand-nth pool))))

(def titanic-hotdeck
  (tc/map-columns titanic :HotDeckAge [:Age :Pclass]
                  (fn [age pclass]
                    (if (number? age)
                      age
                      (hot-deck-age pclass)))))

;; ## Question 3 (3 pts): Mean value by Title and Sex
;;
;; Extract `Title` from `Name` and impute missing ages using the mean observed age
;; for each `(Title, Sex)` group, storing the result in `:Agetitle`.
;;
;; **ANSWER**

(defn extract-title [passenger-name]
  (when passenger-name
    (second (re-find #",\s+([A-Za-z ]+)\." passenger-name))))

(def titanic-titled
  (tc/map-columns titanic-hotdeck :Title [:Name] extract-title))

(distinct (:Title titanic-titled))

(def mean-age-by-title-sex
  (into {}
        (for [[k ds] (tc/group-by titanic-titled [:Title :Sex] {:result-type :as-map})
              :let [ages (remove nil? (:Age ds))]]
          [[(:Title k) (:Sex k)]
           (if (seq ages)
             (stats/mean ages)
             (stats/mean known-ages))])))

(def titanic-imputed
  (tc/map-columns titanic-titled :Agetitle [:Age :Title :Sex]
                  (fn [age title sex]
                    (if (number? age)
                      age
                      (get mean-age-by-title-sex [title sex])))))

;; ## Question 4 (1 pt): Evaluation
;;
;; Compare `:HotDeckAge` and `:Agetitle` for passengers whose original `:Age` was missing.
;;
;; **ANSWER**

(-> titanic-imputed
    (tc/select-rows #(nil? (:Age %)))
    (tc/select-columns [:Name :Title :Pclass :Sex :HotDeckAge :Agetitle])
    (tc/head 10))

;; **Discussion:** `:Agetitle` is more informative for testing *women and children first*
;; because titles like `"Master"` specifically identify male children, whereas Hot Deck
;; sampling by `Pclass` alone can assign adult ages to boys. Combining `Title`, `Sex`, and
;; `Pclass` improves imputation even further.
