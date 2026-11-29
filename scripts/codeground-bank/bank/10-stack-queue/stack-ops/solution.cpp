vector<int> solve(vector<int>& ops) {
    vector<int> st, res;
    for (int x : ops) {
        if (x > 0) st.push_back(x);
        else if (st.empty()) res.push_back(-1);
        else { res.push_back(st.back()); st.pop_back(); }
    }
    return res;
}
