package com.um.waterfix.core

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

/**
 * Lazily-created Firebase singletons shared by every module.
 *
 * Repositories default their constructor arguments to these instances, so
 * production code never has to reach for FirebaseAuth/Firestore/Storage directly.
 */
object FirebaseModule {

    val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }
}
