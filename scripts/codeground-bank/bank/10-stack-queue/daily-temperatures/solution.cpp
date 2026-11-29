vector<int> solve(vector<int>& temperatures) {
    int n = temperatures.size();
    vector<int> res(n, 0), st;  // from the right: days that may be the next warmer day
    for (int i = n - 1; i >= 0; i--) {
        while (!st.empty() && temperatures[st.back()] <= temperatures[i]) st.pop_back();
        if (!st.empty()) res[i] = st.back() - i;
        st.push_back(i);
    }
    return res;
}
