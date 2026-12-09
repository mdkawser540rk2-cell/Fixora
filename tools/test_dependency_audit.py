import unittest
from dependency_audit import audit

COORDS = [('org.example', 'lib', '1.0')]
class AuditTest(unittest.TestCase):
    def test_clean(self):
        self.assertEqual(audit(COORDS, lambda _: {'results':[{}]}), [])
    def test_advisory(self):
        self.assertEqual(audit(COORDS, lambda _: {'results':[{'vulns':[{'id':'TEST-1'}]}]}), [{'coordinate':'org.example:lib:1.0','id':'TEST-1'}])
    def test_partial(self):
        with self.assertRaises(ValueError): audit(COORDS, lambda _: {'results':[]})
    def test_unknown(self):
        with self.assertRaises(ValueError): audit(COORDS, lambda _: {'results':[{'error':'test'}]})
    def test_empty(self):
        with self.assertRaises(ValueError): audit([], lambda _: {})
    def test_pagination(self):
        def query(q):
            return {'results':[{'vulns':[{'id':'TEST-2'}]}]} if q[0].get('page_token') else {'results':[{'next_page_token':'next'}]}
        self.assertEqual(audit(COORDS, query)[0]['id'], 'TEST-2')
if __name__ == '__main__': unittest.main()
