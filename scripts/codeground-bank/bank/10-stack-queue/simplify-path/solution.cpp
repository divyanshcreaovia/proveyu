string solve(string path) {
    vector<string> st;
    size_t i = 0, n = path.size();
    while (i < n) {
        while (i < n && path[i] == '/') i++;
        size_t j = i;
        while (j < n && path[j] != '/') j++;
        string part = path.substr(i, j - i);
        i = j;
        if (part.empty() || part == ".") continue;
        if (part == "..") {
            if (!st.empty()) st.pop_back();
        } else {
            st.push_back(part);
        }
    }
    string res;
    for (const string& p : st) res += "/" + p;
    return res.empty() ? "/" : res;
}
