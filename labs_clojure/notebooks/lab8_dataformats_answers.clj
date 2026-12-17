;; # Lab 8: Dates and Formats
;;
;; *IE 0015 Information Systems — Clojure (Noj & Clay) version of `lab8DataformatsAnswers.Rmd`*

(ns lab8-dataformats-answers
  {:clay {:quarto {:title "Lab 8: Dates and Formats"
                   :author "IE 0015 Information Systems"
                   :date "February 2020"}}}
  (:require [tablecloth.api :as tc]
            [scicloj.metamorph.ml.rdatasets :as rdatasets]
            [scicloj.tableplot.v1.plotly :as plotly]
            [scicloj.kindly.v4.kind :as kind])
  (:import [java.time LocalDate LocalTime]
           [java.time.format DateTimeFormatter]))

;; Load the `beaver1` and `beaver2` datasets (1990 Wisconsin beaver body temperature data)
;; from `scicloj.metamorph.ml.rdatasets`.

(def beaver1 (rdatasets/datasets-beaver1beavers))
(def beaver2 (rdatasets/datasets-beaver2beavers))

(tc/info beaver1)
(tc/info beaver2)

;; ## Question 1 (2 pts): Calculate the date for each record
;;
;; Add `day` to December 31, 1989 (since January 1, 1990 is day 1) and list unique dates.
;;
;; **ANSWER**

(def origin-date (LocalDate/of 1989 12 31))

(defn add-beaver-date [ds]
  (tc/map-columns ds :date [:day]
                  (fn [d] (.plusDays origin-date (long d)))))

(def beaver1-dated (add-beaver-date beaver1))
(def beaver2-dated (add-beaver-date beaver2))

{:beaver1-dates (distinct (:date beaver1-dated))
 :beaver2-dates (distinct (:date beaver2-dated))}

;; ## Question 2 (3 pts): Parse 24-hour clock timestamps
;;
;; The `time` column stores 24-hour clock times as integers of varying length (1 to 4 digits).
;; Zero-pad to 4 digits (`%04d`), then parse as `HHmm` into `java.time.LocalTime` (`HH:mm`).
;;
;; **ANSWER**

(kind/mermaid
 "flowchart TD
    A[\"Read integer time value (1 to 4 digits)\"] --> B[\"Left-pad with leading zeros to 4 characters ('%04d')\"]
    B --> C[\"Parse 4-character string using format 'HHmm'\"]
    C --> D[\"Return LocalTime (HH:mm)\"]")

(def hhmm-fmt (DateTimeFormatter/ofPattern "HHmm"))

(defn parse-hhmm [t]
  (let [padded (format "%04d" (long t))]
    (LocalTime/parse padded hhmm-fmt)))

(def beaver1-parsed
  (tc/map-columns beaver1-dated :time1 [:time] parse-hhmm))

(tc/head beaver1-parsed 6)
(tc/tail beaver1-parsed 6)

;; ## Question 3 (2 pts): Filter Titanic passengers
;;
;; Using `../data/titanictrain.csv`, list passengers who:
;; - Embarked in Queenstown (`Embarked == "Q"`)
;; - Are female (`Sex == "female"`)
;; - Are known to be under age 19 (`Age < 19`)
;;
;; **ANSWER**

(def titanic
  (tc/dataset "../data/titanictrain.csv" {:key-fn keyword}))

(-> titanic
    (tc/select-rows (fn [row]
                      (and (= "Q" (:Embarked row))
                           (= "female" (:Sex row))
                           (number? (:Age row))
                           (< (:Age row) 19))))
    (tc/select-columns [:Name :Age :Sex :Embarked]))

;; ## Question 4 (3 pts): Histogram of Titanic ages in 5-year bins by Sex
;;
;; **ANSWER**

(let [titanic-ages (tc/select-rows titanic #(number? (:Age %)))]
  (kind/fragment
   (for [sex ["female" "male"]]
     (-> titanic-ages
         (tc/select-rows #(= sex (:Sex %)))
         (plotly/base {:=x :Age
                       :=title (str "Distribution of Age of Titanic Passengers (" sex ")")
                       :=x-title "Age"
                       :=y-title "Number of passengers"})
         (plotly/layer-histogram {:=histogram-nbins 16})))))
