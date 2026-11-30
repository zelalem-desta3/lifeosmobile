import { useMemo, useState } from "react";
import { Alert, Text, View } from "react-native";
import { Stack } from "expo-router";
import { useApp, useCollection } from "../src/state/AppProvider";
import { Body, Bar, Btn, Card, Empty, Eyebrow, Field, Pill, Row, Screen, Title } from "../src/ui/kit";
import { c } from "../src/ui/theme";
import type { Doc } from "../src/db/store";
import { calculateFutureValue, validateScenario } from "../src/features/simulator";

export default function FutureSimulator() {
  const { store } = useApp(); const { items, loading } = useCollection<Doc>("future_scenarios");
  const [name, setName] = useState("Base case"); const [current, setCurrent] = useState("0"); const [monthly, setMonthly] = useState("1000"); const [rate, setRate] = useState("5"); const [years, setYears] = useState("5"); const [currency, setCurrency] = useState("ETB"); const [saving, setSaving] = useState(false);
  const scenarioError = validateScenario({ current: Number(current), monthly: Number(monthly), annualPercent: Number(rate), years: Number(years) });
  const valid = [current, monthly, rate, years].every((x) => x.trim() !== "") && scenarioError === null;
  const result = useMemo(() => valid ? calculateFutureValue(Number(current), Number(monthly), Number(rate), Number(years)) : 0, [current, monthly, rate, years, valid]);
  const contributions = Number(current || 0) + Number(monthly || 0) * Number(years || 0) * 12;
  const growth = Math.max(0, result - contributions);
  async function save() {
    if (!valid) { Alert.alert("Check your assumptions", scenarioError ?? "Complete all fields."); return; }
    setSaving(true);
    try { await store.put("future_scenarios", { title: name.trim() || "Untitled scenario", current: Number(current), monthly: Number(monthly), annualReturn: Number(rate), years: Number(years), currency: currency.toUpperCase(), projected: result, contributed: contributions, growth, assumptions: "Monthly contributions at month-end; fixed nominal annual rate compounded monthly; excludes fees, taxes, inflation and volatility." }); }
    catch (e) { Alert.alert("Scenario not saved", e instanceof Error ? e.message : "Please retry."); }
    finally { setSaving(false); }
  }
  return <Screen>
    <Stack.Screen options={{ title: "Future Simulator" }}/>
    <Eyebrow>SCENARIO PLANNING</Eyebrow><Title sub="Explore how savings assumptions change a possible future. This is a deterministic illustration, not a prediction or investment advice.">Future Simulator</Title>
    <Card>
      <Field label="Scenario name" value={name} onChangeText={setName} placeholder="Base case" maxLength={80}/>
      <Field label={`Current savings (${currency})`} value={current} onChangeText={setCurrent} keyboardType="decimal-pad" placeholder="0"/>
      <Field label={`Monthly contribution (${currency})`} value={monthly} onChangeText={setMonthly} keyboardType="decimal-pad" placeholder="1000"/>
      <Field label="Annual assumed return (%)" value={rate} onChangeText={setRate} keyboardType="decimal-pad" placeholder="5"/>
      <Field label="Time horizon (years)" value={years} onChangeText={setYears} keyboardType="numeric" placeholder="5"/>
      <Field label="Currency code" value={currency} onChangeText={setCurrency} maxLength={3} placeholder="ETB"/>
      {!valid ? <Body style={{ color: c.bad, marginBottom: 10 }}>{scenarioError ?? "Complete all fields."}</Body> : null}
      <Card tone="accent" style={{ marginBottom: 0 }}>
        <Eyebrow>ILLUSTRATIVE FUTURE VALUE</Eyebrow><Text style={{ color: c.text, fontSize: 29, fontWeight: "900" }}>{currency.toUpperCase()} {result.toLocaleString(undefined, { maximumFractionDigits: 0 })}</Text>
        <Row style={{ justifyContent: "space-between", marginTop: 8 }}><Body muted style={{ fontSize: 12 }}>Total contributions</Body><Body style={{ color: c.text, fontWeight: "800" }}>{contributions.toLocaleString(undefined, { maximumFractionDigits: 0 })}</Body></Row>
        <Row style={{ justifyContent: "space-between", marginTop: 4 }}><Body muted style={{ fontSize: 12 }}>Illustrative growth</Body><Body style={{ color: c.accent, fontWeight: "800" }}>{growth.toLocaleString(undefined, { maximumFractionDigits: 0 })}</Body></Row>
        <View style={{ marginTop: 12 }}><Bar value={result > 0 ? contributions / result * 100 : 0}/><Body muted style={{ fontSize: 10, marginTop: 5 }}>Contribution share of projected value</Body></View>
      </Card>
      <Btn label="Save this scenario" busy={saving} disabled={!valid} onPress={() => void save()}/>
    </Card>
    <Eyebrow>SAVED SCENARIOS</Eyebrow>
    {loading ? <Card><Body muted>Loading scenarios…</Body></Card> : items.length === 0 ? <Empty title="No scenarios saved" hint="Save a baseline, then compare it with a more conservative or ambitious assumption."/> : items.map((item) => <Card key={item.id}><Row style={{ justifyContent: "space-between" }}><Body style={{ color: c.text, fontWeight: "800" }}>{String(item.title)}</Body><Pill label={`${item.years} years`} tone="info"/></Row><Text style={{ color: c.accent, fontWeight: "900", fontSize: 21, marginTop: 8 }}>{String(item.currency)} {Number(item.projected ?? 0).toLocaleString(undefined, { maximumFractionDigits: 0 })}</Text><Body muted style={{ fontSize: 12, marginTop: 4 }}>Assumed {String(item.annualReturn ?? "—")}% annual return · {Number(item.monthly ?? 0).toLocaleString()} monthly contribution</Body><Btn small kind="quiet" label="Delete scenario" onPress={() => Alert.alert("Delete scenario?", "This saved scenario will be removed.", [{ text: "Cancel", style: "cancel" }, { text: "Delete", style: "destructive", onPress: () => void store.remove("future_scenarios", item.id) }])}/></Card>)}
    <Card tone="warn"><Body style={{ color: c.text, fontWeight: "800" }}>Model assumptions</Body><Body muted style={{ fontSize: 12, marginTop: 5 }}>The calculation assumes constant monthly contributions and a fixed monthly-compounded return. It ignores inflation, taxes, fees, exchange-rate changes, contribution timing differences and market losses. Real outcomes can be lower, including negative.</Body></Card>
  </Screen>;
}
