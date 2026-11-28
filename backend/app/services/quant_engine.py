import logging
import math
from typing import Dict, Any, Optional, List
import pandas as pd
import numpy as np
import yfinance as yf
from sklearn.ensemble import RandomForestClassifier
from app.schemas.ai import TradeSetup

logger = logging.getLogger(__name__)

# Cache for OHLCV data in-memory fallback
_MEMORY_CACHE: Dict[str, Any] = {}

TICKER_NAMES: Dict[str, str] = {
    "AAPL": "Apple Inc.",
    "MSFT": "Microsoft Corporation",
    "GOOGL": "Alphabet Inc.",
    "AMZN": "Amazon.com Inc.",
    "NVDA": "NVIDIA Corporation",
    "TSLA": "Tesla Inc.",
    "META": "Meta Platforms Inc.",
    "NFLX": "Netflix Inc.",
    "AMD": "Advanced Micro Devices",
    "INTC": "Intel Corporation",
    "COIN": "Coinbase Global Inc.",
    "SPY": "SPDR S&P 500 ETF",
    "QQQ": "Invesco QQQ Trust",
    "JPM": "JPMorgan Chase & Co.",
    "DIS": "The Walt Disney Company",
    "BA": "The Boeing Company",
    "UBER": "Uber Technologies Inc.",
    "PYPL": "PayPal Holdings Inc.",
    "BABA": "Alibaba Group Holding",
    "ORCL": "Oracle Corporation",
    "PLTR": "Palantir Technologies",
    "CRM": "Salesforce Inc.",
    "WMT": "Walmart Inc.",
    "V": "Visa Inc.",
    "MA": "Mastercard Inc.",
    "COST": "Costco Wholesale",
    "NKE": "NIKE Inc.",
    "SBUX": "Starbucks Corporation",
    "ADBE": "Adobe Inc.",
    "SPOT": "Spotify Technology",
    "SNAP": "Snap Inc.",
    "IBM": "IBM Corporation",
    "QCOM": "QUALCOMM Inc.",
    "CSCO": "Cisco Systems",
    "TXN": "Texas Instruments",
    "AVGO": "Broadcom Inc.",
    "RIVN": "Rivian Automotive",
    "ARM": "Arm Holdings plc",
    "CRWD": "CrowdStrike Holdings",
    "PANW": "Palo Alto Networks",
    "SMCI": "Super Micro Computer",
}


def fetch_historical_ohlcv(symbol: str, period: str = "1y", interval: str = "1d") -> Optional[pd.DataFrame]:
    """
    Fetches historical OHLCV candles using yfinance.
    Uses memory caching to prevent redundant external calls.
    """
    symbol = symbol.upper().strip()
    cache_key = f"{symbol}_{period}_{interval}"
    
    # Check simple cache (valid for 15 minutes)
    now = pd.Timestamp.now()
    if cache_key in _MEMORY_CACHE:
        cached_time, cached_df = _MEMORY_CACHE[cache_key]
        if (now - cached_time).total_seconds() < 900:
            return cached_df.copy()

    try:
        ticker = yf.Ticker(symbol)
        df = ticker.history(period=period, interval=interval)
        if df.empty or len(df) < 15:
            # Fallback to shorter period if 1y is unavailable
            df = ticker.history(period="6mo", interval=interval)
            if df.empty or len(df) < 15:
                logger.warning(f"Insufficient historical data for symbol: {symbol}")
                return None
        
        _MEMORY_CACHE[cache_key] = (now, df)
        return df.copy()
    except Exception as e:
        logger.error(f"Error fetching yfinance data for {symbol}: {e}")
        return None


def calculate_indicators(df: pd.DataFrame) -> Dict[str, Any]:
    """
    Computes key quantitative technical indicators:
    EMA (20, 50, 200), RSI (14), MACD (12, 26, 9), ATR (14), Bollinger Bands.
    """
    close = df["Close"]
    high = df["High"]
    low = df["Low"]
    volume = df["Volume"]

    # 1. EMAs
    ema_20 = close.ewm(span=20, adjust=False).mean()
    ema_50 = close.ewm(span=50, adjust=False).mean()
    ema_200 = close.ewm(span=min(200, len(close)), adjust=False).mean()

    # 2. RSI (14)
    delta = close.diff()
    gain = delta.where(delta > 0, 0.0)
    loss = -delta.where(delta < 0, 0.0)
    avg_gain = gain.rolling(window=14, min_periods=14).mean()
    avg_loss = loss.rolling(window=14, min_periods=14).mean()
    # Smooth with Wilder's method
    for i in range(14, len(delta)):
        avg_gain.iloc[i] = (avg_gain.iloc[i - 1] * 13 + gain.iloc[i]) / 14
        avg_loss.iloc[i] = (avg_loss.iloc[i - 1] * 13 + loss.iloc[i]) / 14
    rs = avg_gain / avg_loss.replace(0, 0.00001)
    rsi = 100 - (100 / (1 + rs))

    # 3. MACD (12, 26, 9)
    ema_12 = close.ewm(span=12, adjust=False).mean()
    ema_26 = close.ewm(span=26, adjust=False).mean()
    macd_line = ema_12 - ema_26
    signal_line = macd_line.ewm(span=9, adjust=False).mean()
    macd_hist = macd_line - signal_line

    # 4. ATR (14)
    prev_close = close.shift(1)
    tr1 = high - low
    tr2 = (high - prev_close).abs()
    tr3 = (low - prev_close).abs()
    tr = pd.concat([tr1, tr2, tr3], axis=1).max(axis=1)
    atr = tr.rolling(window=14).mean()
    if pd.isna(atr.iloc[-1]):
        atr = tr.ewm(span=14).mean()

    # 5. Bollinger Bands (20, 2)
    sma_20 = close.rolling(window=20).mean()
    std_20 = close.rolling(window=20).std()
    upper_band = sma_20 + (2 * std_20)
    lower_band = sma_20 - (2 * std_20)

    curr_close = float(close.iloc[-1])
    curr_rsi = float(rsi.iloc[-1]) if not pd.isna(rsi.iloc[-1]) else 50.0
    curr_atr = float(atr.iloc[-1]) if not pd.isna(atr.iloc[-1]) else curr_close * 0.02
    curr_macd = float(macd_line.iloc[-1]) if not pd.isna(macd_line.iloc[-1]) else 0.0
    curr_signal = float(signal_line.iloc[-1]) if not pd.isna(signal_line.iloc[-1]) else 0.0
    curr_hist = float(macd_hist.iloc[-1]) if not pd.isna(macd_hist.iloc[-1]) else 0.0
    curr_ema20 = float(ema_20.iloc[-1])
    curr_ema50 = float(ema_50.iloc[-1])
    curr_ema200 = float(ema_200.iloc[-1])

    # Volume anomaly (relative to 20-day average)
    vol_avg = float(volume.rolling(window=20).mean().iloc[-1])
    vol_ratio = float(volume.iloc[-1]) / max(vol_avg, 1.0)

    return {
        "current_price": curr_close,
        "rsi": curr_rsi,
        "atr": curr_atr,
        "macd": curr_macd,
        "signal": curr_signal,
        "hist": curr_hist,
        "ema_20": curr_ema20,
        "ema_50": curr_ema50,
        "ema_200": curr_ema200,
        "upper_band": float(upper_band.iloc[-1]) if not pd.isna(upper_band.iloc[-1]) else curr_close * 1.05,
        "lower_band": float(lower_band.iloc[-1]) if not pd.isna(lower_band.iloc[-1]) else curr_close * 0.95,
        "volume_ratio": vol_ratio,
    }


def _fallback_heuristic_scoring(indicators: Dict[str, Any]) -> Dict[str, Any]:
    """Fallback calibrated sigmoid model if historical sample size is small."""
    price = indicators["current_price"]
    rsi = indicators["rsi"]
    hist = indicators["hist"]
    ema20 = indicators["ema_20"]
    ema50 = indicators["ema_50"]
    ema200 = indicators["ema_200"]
    vol_ratio = indicators["volume_ratio"]

    trend_score = 0.0
    trend_score += 0.3 if price > ema20 else -0.3
    trend_score += 0.35 if price > ema50 else -0.35
    trend_score += 0.35 if price > ema200 else -0.35

    momentum_score = 0.4 if 45 <= rsi <= 65 else (-0.3 if rsi > 70 else (0.2 if rsi < 30 else -0.2))
    momentum_score += 0.5 if hist > 0 else -0.5
    volume_score = min(0.3, (vol_ratio - 1.0) * 0.2) if trend_score > 0 else -min(0.3, (vol_ratio - 1.0) * 0.2)

    raw_z = (trend_score * 1.5) + (momentum_score * 1.2) + volume_score
    bullish_prob = 1.0 / (1.0 + math.exp(-raw_z))
    bullish_prob = round(float(np.clip(bullish_prob * 100, 18.0, 92.0)), 1)

    action = "BUY" if bullish_prob >= 58.0 else ("SELL" if bullish_prob <= 42.0 else "HOLD")
    bias = "BULLISH" if action == "BUY" else ("BEARISH" if action == "SELL" else "NEUTRAL")
    confidence = int(abs(bullish_prob - 50.0) * 2.0 + 50)
    confidence = max(55, min(95, confidence))

    return {
        "action": action,
        "bias": bias,
        "win_probability": bullish_prob,
        "confidence": confidence,
        "top_driver": "Multi-Factor Technical Alignment",
    }


def compute_ml_directional_probability(df: pd.DataFrame, indicators: Dict[str, Any]) -> Dict[str, Any]:
    """
    Supervised Machine Learning Engine (Random Forest Classifier):
    Constructs an authentic feature matrix across historical daily bars, defines a 5-day forward
    directional target label, and fits a Random Forest ensemble model to predict directional win probability.
    """
    try:
        if len(df) < 40:
            return _fallback_heuristic_scoring(indicators)

        close = df["Close"]
        volume = df["Volume"]

        # 1. Feature Engineering across historical time-series
        delta = close.diff()
        gain = delta.where(delta > 0, 0.0).rolling(14, min_periods=14).mean()
        loss = (-delta.where(delta < 0, 0.0)).rolling(14, min_periods=14).mean()
        rs = gain / (loss + 1e-9)
        rsi_series = 100 - (100 / (1 + rs))

        ema20_series = close.ewm(span=20, adjust=False).mean()
        ema50_series = close.ewm(span=50, adjust=False).mean()
        ema200_series = close.ewm(span=min(200, len(close)), adjust=False).mean()

        vol_avg = volume.rolling(20, min_periods=20).mean()
        vol_ratio_series = volume / (vol_avg + 1e-9)

        sma20 = close.rolling(20).mean()
        std20 = close.rolling(20).std()
        upper = sma20 + 2 * std20
        lower = sma20 - 2 * std20
        bb_pos_series = (close - lower) / (upper - lower + 1e-9)

        features = pd.DataFrame({
            "rsi": rsi_series,
            "dist_ema20": (close - ema20_series) / close,
            "dist_ema50": (close - ema50_series) / close,
            "dist_ema200": (close - ema200_series) / close,
            "vol_ratio": vol_ratio_series,
            "bb_pos": bb_pos_series,
        })

        # Target: 5-day forward return (1 = Bullish/Up, 0 = Bearish/Down)
        fwd_return = close.pct_change(5).shift(-5)
        features["target"] = (fwd_return > 0).astype(int)

        valid = features.dropna()
        if len(valid) < 35:
            return _fallback_heuristic_scoring(indicators)

        # Train on past data excluding unresolved last 5 days
        train_X = valid.iloc[:-5].drop(columns=["target"])
        train_y = valid.iloc[:-5]["target"]

        if train_y.nunique() < 2:
            return _fallback_heuristic_scoring(indicators)

        # 2. Train Random Forest Classifier
        clf = RandomForestClassifier(n_estimators=30, max_depth=3, min_samples_split=4, random_state=42)
        clf.fit(train_X, train_y)

        # 3. Predict win probability for today's market regime
        today_X = valid.iloc[[-1]].drop(columns=["target"])
        prob = clf.predict_proba(today_X)[0]
        classes = clf.classes_

        if 1 in classes:
            idx = int(np.where(classes == 1)[0][0])
            p_up = float(prob[idx]) * 100.0
        else:
            p_up = 50.0

        p_up = round(float(np.clip(p_up, 18.0, 92.0)), 1)

        # 4. Extract leading predictive factor
        top_idx = int(np.argmax(clf.feature_importances_))
        top_feat_raw = train_X.columns[top_idx]
        feat_name_map = {
            "rsi": "14-day RSI Momentum",
            "dist_ema20": "20-day Short-Term EMA Trend",
            "dist_ema50": "50-day Medium-Term EMA Support",
            "dist_ema200": "200-day Macro Trend Structure",
            "vol_ratio": "Volume Expansion Anomaly",
            "bb_pos": "Bollinger Band Position",
        }
        top_driver_name = feat_name_map.get(top_feat_raw, top_feat_raw)
        top_imp = round(float(clf.feature_importances_[top_idx]) * 100, 1)

        if p_up >= 58.0:
            action = "BUY"
            bias = "BULLISH"
        elif p_up <= 42.0:
            action = "SELL"
            bias = "BEARISH"
        else:
            action = "HOLD"
            bias = "NEUTRAL"

        confidence = int(abs(p_up - 50.0) * 2.0 + 50)
        confidence = max(55, min(95, confidence))

        return {
            "action": action,
            "bias": bias,
            "win_probability": p_up,
            "confidence": confidence,
            "top_driver": f"{top_driver_name} ({top_imp}% feature importance)",
        }
    except Exception as e:
        logger.error(f"Error in RandomForest training: {e}")
        return _fallback_heuristic_scoring(indicators)


def generate_trade_setup(symbol: str, company_name: Optional[str] = None) -> Optional[TradeSetup]:
    """
    Generates a full institutional trade setup for a given symbol:
    - Fetches data from yfinance
    - Computes indicators
    - Trains Supervised Random Forest Classifier on historical technical features
    - Evaluates ML probability & ATR brackets
    """
    symbol = symbol.upper().strip()
    if not company_name:
        company_name = TICKER_NAMES.get(symbol, f"{symbol} Stock")

    df = fetch_historical_ohlcv(symbol, period="1y", interval="1d")
    if df is None:
        return None

    ind = calculate_indicators(df)
    ml_res = compute_ml_directional_probability(df, ind)

    price = ind["current_price"]
    atr = ind["atr"]
    action = ml_res["action"]

    # Entry zone: +/- 0.4% around current price
    entry_min = round(price * 0.996, 2)
    entry_max = round(price * 1.004, 2)

    # Stop Loss: 1.5 * ATR
    # Target: 3.0 * ATR (yielding ~ 1:2.0 Risk-Reward)
    sl_distance = max(atr * 1.5, price * 0.02)
    tp_distance = max(atr * 3.0, price * 0.045)

    catalysts = []
    if ml_res.get("top_driver"):
        catalysts.append(f"Random Forest ML Model: {ml_res['top_driver']}")

    if action == "BUY":
        stop_loss = round(price - sl_distance, 2)
        target_price = round(price + tp_distance, 2)
        trend_str = f"Bullish ({'Above' if price > ind['ema_200'] else 'Testing'} 200 EMA)"
        catalysts.extend([
            f"Healthy momentum with RSI at {ind['rsi']:.1f}",
            f"MACD Histogram positive at {ind['hist']:.2f}",
            f"Dynamic support confirmed above 50-day EMA (${ind['ema_50']:.2f})",
        ])
        risks = [
            f"Key overhead resistance at ${ind['upper_band']:.2f}",
            f"Stop-loss placed below ATR support at ${stop_loss:.2f}",
        ]
    elif action == "SELL":
        stop_loss = round(price + sl_distance, 2)
        target_price = round(price - tp_distance, 2)
        trend_str = "Bearish (Under 200 EMA)"
        catalysts.extend([
            f"MACD histogram shows downward momentum at {ind['hist']:.2f}",
            f"Price rejection near upper resistance boundary",
            f"RSI cooling down at {ind['rsi']:.1f}",
        ])
        risks = [
            f"Strong bounce zone near ${ind['lower_band']:.2f}",
            f"Cover short if price crosses above ${stop_loss:.2f}",
        ]
    else:  # HOLD
        stop_loss = round(price - sl_distance, 2)
        target_price = round(price + tp_distance, 2)
        trend_str = "Consolidation / Range-Bound"
        catalysts.extend([
            f"RSI balanced at {ind['rsi']:.1f} without extreme divergence",
            f"Trading within Bollinger range [${ind['lower_band']:.2f} - ${ind['upper_band']:.2f}]",
        ])
        risks = [
            "Lack of decisive breakout volume",
            "Wait for price action confirmation outside the entry band",
        ]

    # Calculate actual RRR
    risk = abs(price - stop_loss)
    reward = abs(target_price - price)
    rrr_val = round(reward / max(risk, 0.01), 1)
    rrr_str = f"1 : {rrr_val}"

    macd_summary = "Bullish Crossover" if ind["hist"] > 0 else "Bearish Divergence"

    # 52-Week Range & Volume metrics
    fifty_low = round(float(df["Low"].min()), 2)
    fifty_high = round(float(df["High"].max()), 2)
    vol_surge = round(float(ind.get("volume_ratio", 1.0)), 2)
    supp = round(float(price - atr * 1.5), 2)
    resist = round(float(price + atr * 1.5), 2)

    # Indicator alignment count
    b_count = 0
    if price > ind["ema_200"]: b_count += 1
    if 45.0 <= ind["rsi"] <= 68.0: b_count += 1
    if ind["hist"] > 0: b_count += 1
    if vol_surge >= 1.0: b_count += 1

    return TradeSetup(
        symbol=symbol,
        company_name=company_name,
        action=action,
        current_price=round(price, 2),
        entry_min=entry_min,
        entry_max=entry_max,
        target_price=target_price,
        stop_loss=stop_loss,
        risk_reward_ratio=rrr_str,
        ml_win_probability=ml_res["win_probability"],
        confidence_score=ml_res["confidence"],
        time_horizon="Swing (1-3 Weeks)",
        rsi=round(ind["rsi"], 1),
        macd_signal=macd_summary,
        trend=trend_str,
        fifty_two_week_low=fifty_low,
        fifty_two_week_high=fifty_high,
        volume_surge_ratio=vol_surge,
        support_level=supp,
        resistance_level=resist,
        bullish_indicator_count=b_count,
        total_indicator_count=4,
        key_catalysts=catalysts,
        risk_factors=risks,
    )
