;; # Lab 8: Character Strings
;;
;; *IE 0015 Information Systems — Clojure (Noj & Clay) version of `lab8CharactersAnswers.Rmd`*

(ns lab8-characters-answers
  {:clay {:quarto {:title "Lab 8: Character Strings"
                   :author "IE 0015 Information Systems"
                   :date "February 27-28, 2020"}}}
  (:require [tablecloth.api :as tc]
            [scicloj.kindly.v4.kind :as kind]))

;; Load the Titanic training dataset.

(def titanic
  (tc/dataset "../data/titanictrain.csv" {:key-fn keyword}))

;; ## Question 1 (3 pts)
;;
;; How do you identify the title (`Mr.`, `Mrs.`, `Miss.`, etc.) of a passenger in the Titanic data?
;;
;; **ANSWER**
;;
;; 1. Look in the `Name` field and find the comma after the last name.
;; 2. The title starts two characters after the comma (after `", "`).
;; 3. The title ends with a period (`.`).

(kind/mermaid
 "flowchart TD
    A[\"Read passenger Name string\"] --> B[\"Locate ', ' following last name\"]
    B --> C[\"Match uppercase letter followed by lowercase letters ending in '.'\"]
    C --> D[\"Extract substring starting 2 chars after comma through period\"]
    D --> E[\"Return passenger Title\"]")

;; ## Question 2 (5 pts)
;;
;; Extract the title of each passenger using a regular expression and list all unique titles.
;;
;; **ANSWER**

(defn get-title
  "Extracts the title following ', ' and ending with '.' from a passenger name."
  [passenger-name]
  (when passenger-name
    (second (re-find #", ([A-Z][a-z]*\.)" passenger-name))))

(def titanic-titled
  (tc/map-columns titanic :Title [:Name] get-title))

;; Unique titles:

(-> titanic-titled
    (tc/unique-by :Title)
    (tc/select-columns [:Title]))

;; ## Question 3 (2 pts)
;;
;; How many passengers have each title?
;;
;; **ANSWER**

(-> titanic-titled
    (tc/group-by [:Title])
    (tc/aggregate {:count tc/row-count})
    (tc/order-by [:count] :desc))
