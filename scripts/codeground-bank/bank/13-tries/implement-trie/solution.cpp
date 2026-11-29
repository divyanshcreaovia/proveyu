vector<string> solve(vector<string>& ops) {
    // a sorted set: a prefix is present iff the first word >= it starts with it
    set<string> words;
    vector<string> out;
    for (auto& t : ops) {
        string w = t.substr(2);
        if (t[0] == 'i') { words.insert(w); continue; }
        bool found;
        if (t[0] == 's') found = words.count(w) > 0;
        else {
            auto it = words.lower_bound(w);
            found = it != words.end() && it->compare(0, w.size(), w) == 0;
        }
        out.push_back(found ? "true" : "false");
    }
    return out;
}
