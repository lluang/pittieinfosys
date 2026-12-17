;; # Lab 9: Advanced Programming — (S, s) Inventory Policy
;;
;; *IE 0015 Information Systems — Clojure (Noj & Clay) version of `lab9FunctionsAnswers.Rmd`*

(ns lab9-functions-answers
  {:clay {:quarto {:title "Lab 9: Advanced Programming"
                   :author "IE 0015 Information Systems"
                   :date "March 2017"}}}
  (:require [tablecloth.api :as tc]
            [tech.v3.datatype.functional :as dfn]
            [scicloj.tableplot.v1.plotly :as plotly]
            [scicloj.kindly.v4.kind :as kind]))

;; An $(S, s)$ inventory policy orders $q = S - I$ whenever inventory $I$ falls below $s$
;; after the day's demand $d$.

;; ## Question 1 (4 pts): Single-day $(S, s)$ policy function
;;
;; Returns `{:end-inv :order-q :shortage}` given `S`, `s`, starting inventory `I`, and demand `d`.
;;
;; **ANSWER**

(defn ss-policy
  "Evaluates one period of an (S, s) inventory policy."
  [S s I d]
  (let [final-i  (- (long I) (long d))
        shortage (if (neg? final-i) (- final-i) 0)
        order?   (< final-i s)
        order-q  (if order? (- S final-i) 0)
        end-inv  (if order? S final-i)]
    {:end-inv  end-inv
     :order-q  order-q
     :shortage shortage}))

;; Test cases:

{:test-1 (ss-policy 5 3 4 2)
 :test-2 (ss-policy 5 3 4 8)}

;; ## Question 2 (6 pts): Simulate four $(S, s)$ policies over 100 days
;;
;; Policies: `(8, 2)`, `(8, 4)`, `(10, 2)`, `(10, 4)` with daily demand ~ Uniform{1..10}
;; and initial inventory = `S`.
;;
;; **ANSWER**

(def policies
  [{:S 8  :s 2}
   {:S 8  :s 4}
   {:S 10 :s 2}
   {:S 10 :s 4}])

(defn evaluate-policy
  "Simulates an (S, s) inventory policy for `days` periods with discrete Uniform(1..10) demand."
  [S s days]
  (loop [day 1
         inv S
         acc []]
    (if (> day days)
      (tc/dataset acc)
      (let [demand (inc (rand-int 10))
            {:keys [end-inv order-q shortage]} (ss-policy S s inv demand)]
        (recur (inc day)
               end-inv
               (conj acc {:day day
                          :inventory end-inv
                          :orderq order-q
                          :shortageq shortage}))))))

(def policy-results
  (mapv (fn [{:keys [S s]}]
          (let [sim (evaluate-policy S s 100)]
            {:S S
             :s s
             :avg-inventory (dfn/mean (:inventory sim))
             :total-shortage (dfn/sum (:shortageq sim))
             :sim sim}))
        policies))

;; Summary table of average inventory and total shortages across all four policies:

(tc/dataset (map #(dissoc % :sim) policy-results))

;; Daily inventory (line) and shortages (bar) for each policy:

(kind/fragment
 (for [{:keys [S s sim]} policy-results]
   (-> sim
       (plotly/base {:=x :day
                     :=title (format "S=%d, s=%d policy — inventory and shortages" S s)
                     :=x-title "Day"
                     :=y-title "Daily Quantity"})
       (plotly/layer-line {:=y :inventory :=name "Inventory"})
       (plotly/layer-bar {:=y :shortageq :=name "Shortages"}))))
