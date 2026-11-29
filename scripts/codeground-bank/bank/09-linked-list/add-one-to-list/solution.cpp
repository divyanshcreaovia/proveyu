ListNode* solve(ListNode* head) {
    vector<ListNode*> v;
    for (ListNode* p = head; p; p = p->next) v.push_back(p);
    int carry = 1;
    for (int i = (int) v.size() - 1; i >= 0 && carry; i--) {
        int s = v[i]->val + carry;
        v[i]->val = s % 10;
        carry = s / 10;
    }
    if (carry) { ListNode* n = new ListNode(1); n->next = head; head = n; }
    return head;
}
