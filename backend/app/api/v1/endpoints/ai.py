import asyncio
from typing import Optional
from fastapi import APIRouter, HTTPException, Depends
from app.schemas.ai import AIChatRequest, AIChatResponse, TradeSetup
from app.services.groq_service import groq_advisor
from app.services.quant_engine import generate_trade_setup

router = APIRouter(prefix="/ai", tags=["Trade AI"])


@router.post("/chat", response_model=AIChatResponse)
async def chat_with_trade_ai(request: AIChatRequest):
    """
    Submits a conversational trading prompt to Trade AI.
    Runs quantitative technical analysis and predictive ML if a symbol is mentioned,
    then generates an institutional thesis via Groq.
    """
    try:
        response = await groq_advisor.get_chat_response(
            message=request.message,
            active_symbol=request.active_symbol,
            history=request.history,
            portfolio_context=request.portfolio_context,
        )
        return response
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Failed to generate Trade AI response: {str(e)}")


@router.get("/analyze/{symbol}", response_model=TradeSetup)
async def get_stock_analysis(symbol: str):
    """
    Direct endpoint to retrieve institutional Quant & ML trade setup for a specific stock ticker.
    """
    symbol = symbol.upper().strip()
    try:
        setup = await asyncio.to_thread(generate_trade_setup, symbol)
        if not setup:
            raise HTTPException(status_code=404, detail=f"Could not retrieve market data or generate setup for {symbol}")
        return setup
    except HTTPException:
        raise
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Error analyzing {symbol}: {str(e)}")
