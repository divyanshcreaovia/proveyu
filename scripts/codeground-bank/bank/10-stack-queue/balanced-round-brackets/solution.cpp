bool solve(string s) {
    vector<char> st;
    for (char c : s) {
        if (c == '(') st.push_back(c);
        else if (st.empty()) return false;
        else st.pop_back();
    }
    return st.empty();
}
