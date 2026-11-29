vector<int> solve(vector<int>& asteroids) {
    vector<int> st;
    for (int a : asteroids) {
        if (a > 0) { st.push_back(a); continue; }
        while (!st.empty() && st.back() > 0 && st.back() < -a) st.pop_back();
        if (!st.empty() && st.back() > 0) {
            if (st.back() == -a) st.pop_back();
        } else {
            st.push_back(a);
        }
    }
    return st;
}
