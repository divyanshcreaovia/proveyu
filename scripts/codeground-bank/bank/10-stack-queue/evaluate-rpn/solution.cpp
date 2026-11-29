int solve(vector<string>& tokens) {
    vector<long long> st;
    for (const string& t : tokens) {
        if (t.size() == 1 && string("+-*/").find(t[0]) != string::npos) {
            long long b = st.back(); st.pop_back();
            long long a = st.back(); st.pop_back();
            long long r;
            switch (t[0]) {
                case '+': r = a + b; break;
                case '-': r = a - b; break;
                case '*': r = a * b; break;
                default: r = a / b;  // C++ division truncates toward zero
            }
            st.push_back(r);
        } else {
            st.push_back(stoll(t));
        }
    }
    return (int)st.back();
}
