package com.example.smartspend;

import android.os.Handler;
import android.os.Looper;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.Map;

public class BudgetHelper {

    private static String checkedKey = "";

    private static DocumentReference meta(FirebaseFirestore db, String uid) {
        return db.collection("users").document(uid)
                .collection("settings").document("budgetMeta");
    }

    public static void ensureCurrentMonth(FirebaseFirestore db, String uid, Runnable onDone) {
        String period = FinanceUtil.currentPeriod();
        String key = uid + "|" + period;
        if (key.equals(checkedKey)) {
            onDone.run();
            return;
        }

        CollectionReference budgets = db.collection("users").document(uid)
                .collection("budgets");

        budgets.whereEqualTo("period", period).limit(1).get()
                .addOnSuccessListener(current -> {
                    if (!current.isEmpty()) {
                        checkedKey = key;
                        onDone.run();
                        return;
                    }
                    // No budgets this month: was last month's already copied once?
                    meta(db, uid).get()
                            .addOnSuccessListener(metaDoc -> {
                                if (period.equals(metaDoc.getString("carriedPeriod"))) {
                                    checkedKey = key; // user removed them on purpose
                                    onDone.run();
                                } else {
                                    copyFromPreviousMonth(db, uid, budgets, period, key, onDone);
                                }
                            })
                            .addOnFailureListener(e -> onDone.run());
                })
                .addOnFailureListener(e -> onDone.run());
    }

    private static void copyFromPreviousMonth(FirebaseFirestore db, String uid,
                                              CollectionReference budgets, String period,
                                              String key, Runnable onDone) {
        budgets.whereEqualTo("period", FinanceUtil.previousPeriod()).get()
                .addOnSuccessListener(previous -> {
                    if (previous.isEmpty()) {
                        checkedKey = key;
                        onDone.run();
                        return;
                    }

                    WriteBatch batch = db.batch();
                    for (DocumentSnapshot d : previous.getDocuments()) {
                        String category = d.getString("category");
                        Long limit = d.getLong("limitAmount");
                        if (category == null || limit == null) continue;

                        Map<String, Object> data = new HashMap<>();
                        data.put("category", category);
                        data.put("limitAmount", limit);
                        data.put("period", period);
                        batch.set(budgets.document(period + "_" + category), data);
                    }
                    Map<String, Object> marker = new HashMap<>();
                    marker.put("carriedPeriod", period);
                    batch.set(meta(db, uid), marker);

                    final boolean[] finished = {false};
                    Runnable finish = () -> {
                        if (finished[0]) return;
                        finished[0] = true;
                        checkedKey = key;
                        onDone.run();
                    };
                    batch.commit().addOnCompleteListener(t -> finish.run());
                    new Handler(Looper.getMainLooper()).postDelayed(finish, 3000);
                })
                .addOnFailureListener(e -> onDone.run());
    }
}