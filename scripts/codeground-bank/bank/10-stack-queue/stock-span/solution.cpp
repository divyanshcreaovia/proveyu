vector<int> solve(vector<int>& prices) {
    int n = prices.size();
    vector<int> res(n);
    vector<pair<int, int>> st;  // (price, span) of the days kept
    for (int i = 0; i < n; i++) {
        int span = 1;
        while (!st.empty() && st.back().first <= prices[i]) {
            span += st.back().second;
            st.pop_back();
        }
        st.push_back({prices[i], span});
        res[i] = span;
    }
    return res;
}
