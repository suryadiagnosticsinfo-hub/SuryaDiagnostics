
        const firebaseConfig = {
            apiKey: "AIzaSyCMKwsWom6EmgeHPFAxWkwfXCHuOTHuPFE",
            authDomain: "suryadiagnostics-b490e.firebaseapp.com",
            projectId: "suryadiagnostics-b490e",
            storageBucket: "suryadiagnostics-b490e.firebasestorage.app",
            messagingSenderId: "42628409439",
            appId: "1:42628409439:web:bd202938e148ba84d8d3ea",
            measurementId: "G-M85T6BW7KC"
        };

        firebase.initializeApp(firebaseConfig);
        const db = firebase.firestore();
        db.enablePersistence({ synchronizeTabs: true }).catch(err => {
            console.warn("Firestore offline persistence status:", err.code);
        });
        const auth = firebase.auth();
    